package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.OnboardingWorkspaceResponse;
import com.panasiuk.pidkati.dto.bookslot.PublicClaimDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.bookslot.BookslotClaimStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceClaim;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceClaimRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.security.auth.ServletResponses;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BookslotClaimService {

    public static final String STATUS_UNCLAIMED = "UNCLAIMED";
    public static final String STATUS_CLAIMED = "CLAIMED";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_INVALID = "INVALID";

    private final BookslotWorkspaceClaimRepository claimRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final UserRepository userRepository;
    private final AuthSessionService authSessionService;
    private final BookslotBillingService billingService;
    private final Clock clock;

    public PublicClaimDto inspect(String rawToken) {
        Lookup lookup = lookup(rawToken);
        if (lookup.claim == null || lookup.workspace == null) {
            return new PublicClaimDto().setStatus(STATUS_INVALID);
        }
        PublicClaimDto dto = new PublicClaimDto()
                .setHostLabel(lookup.workspace.getHostLabel())
                .setTitle(displayTitle(lookup.workspace))
                .setExpiresAt(lookup.claim.getExpiresAt());
        dto.setStatus(publicStatus(lookup));
        return dto;
    }

    public OnboardingWorkspaceResponse claim(
            String rawToken,
            Instant contentResponsibilityAcceptedAt,
            HttpServletRequest httpRequest) {
        User user = workspaceGuard.requireCurrentUser();
        if (workspaceGuard.isPlatformAdmin(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "claim_forbidden_for_admin");
        }
        String boundId = workspaceGuard.workspaceIdFromUser(user);
        Lookup lookup = lookup(rawToken);
        String status = publicStatus(lookup);
        if (STATUS_INVALID.equals(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "token_invalid");
        }
        if (STATUS_EXPIRED.equals(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "token_expired");
        }
        if (STATUS_CLAIMED.equals(status)) {
            if (ownsWorkspace(user, boundId, lookup.workspace)) {
                return toResponse(lookup.workspace, issueToken(user, httpRequest));
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already_claimed");
        }
        if (boundId != null && !boundId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "workspace_already_exists");
        }

        if (contentResponsibilityAcceptedAt == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "content_responsibility_required");
        }

        Instant now = Instant.now(clock);
        lookup.claim.setConsumedAt(now);
        lookup.claim.setIssuedToken(null);
        claimRepository.save(lookup.claim);

        BookslotWorkspace workspace = workspaceRepository.findById(lookup.workspace.getId())
                .orElse(lookup.workspace);
        if (BookslotClaimStatus.CLAIMED.equals(workspace.getClaimStatus())) {
            if (ownsWorkspace(user, boundId, workspace)) {
                return toResponse(workspace, issueToken(user, httpRequest));
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already_claimed");
        }
        if (!BookslotClaimStatus.isUnclaimed(workspace.getClaimStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already_claimed");
        }

        workspace.setClaimStatus(BookslotClaimStatus.CLAIMED);
        workspace.setClaimedAt(now);
        workspace.setOwnerUserId(user.getLogin());
        workspace.setContentResponsibilityAcceptedAt(contentResponsibilityAcceptedAt);
        workspaceRepository.save(workspace);

        Map<String, Object> params = user.getParameters() == null
                ? new HashMap<>()
                : new HashMap<>(user.getParameters());
        params.put("workspaceId", workspace.getId());
        params.put("hostLabel", workspace.getHostLabel());
        user.setParameters(params);
        user.setRoles(ensureSalonOwner(user.getRoles()));
        userRepository.save(user);

        billingService.startTrialIfAbsent(workspace);
        return toResponse(workspace, issueToken(user, httpRequest));
    }

    public void attachPublicClaim(BookslotWorkspace workspace, com.panasiuk.pidkati.dto.bookslot.WorkspacePublicDto dto) {
        if (workspace == null || dto == null || !BookslotClaimStatus.isUnclaimed(workspace.getClaimStatus())) {
            return;
        }
        dto.setClaimStatus(BookslotClaimStatus.UNCLAIMED);
        Instant now = Instant.now(clock);
        List<BookslotWorkspaceClaim> live =
                claimRepository.findByWorkspaceIdAndConsumedAtIsNullOrderByExpiresAtDesc(workspace.getId());
        if (live.isEmpty()) {
            return;
        }
        BookslotWorkspaceClaim claim = live.get(0);
        if (claim.getExpiresAt() == null || !claim.getExpiresAt().isAfter(now) || claim.getIssuedToken() == null) {
            return;
        }
        dto.setClaimToken(claim.getIssuedToken());
        dto.setClaimExpiresAt(claim.getExpiresAt());
    }

    private Lookup lookup(String rawToken) {
        Lookup lookup = new Lookup();
        if (rawToken == null || rawToken.isBlank()) {
            return lookup;
        }
        String hash = BookslotClaimTokens.sha256Hex(rawToken.trim());
        lookup.claim = claimRepository.findByTokenHash(hash).orElse(null);
        if (lookup.claim == null) {
            return lookup;
        }
        lookup.workspace = workspaceRepository.findById(lookup.claim.getWorkspaceId()).orElse(null);
        return lookup;
    }

    private String publicStatus(Lookup lookup) {
        if (lookup.claim == null || lookup.workspace == null) {
            return STATUS_INVALID;
        }
        if (lookup.claim.getConsumedAt() != null
                && BookslotClaimStatus.isUnclaimed(lookup.workspace.getClaimStatus())) {
            return STATUS_INVALID;
        }
        if (BookslotClaimStatus.CLAIMED.equals(lookup.workspace.getClaimStatus())) {
            return STATUS_CLAIMED;
        }
        Instant now = Instant.now(clock);
        if (lookup.claim.getExpiresAt() == null || !lookup.claim.getExpiresAt().isAfter(now)) {
            return STATUS_EXPIRED;
        }
        return STATUS_UNCLAIMED;
    }

    private static boolean ownsWorkspace(User user, String boundId, BookslotWorkspace workspace) {
        if (workspace == null) {
            return false;
        }
        if (boundId != null && boundId.equals(workspace.getId())) {
            return true;
        }
        return user != null && user.getLogin() != null && user.getLogin().equals(workspace.getOwnerUserId());
    }

    private static String displayTitle(BookslotWorkspace workspace) {
        if (workspace.getTitlesByLocale() != null) {
            for (String value : workspace.getTitlesByLocale().values()) {
                if (value != null && !value.isBlank()) {
                    return value;
                }
            }
        }
        return workspace.getHostLabel();
    }

    private List<String> ensureSalonOwner(List<String> existing) {
        List<String> roles = existing == null ? new ArrayList<>() : new ArrayList<>(existing);
        if (!roles.contains("USER") && !roles.contains("ROLE_USER")) {
            roles.add("USER");
        }
        if (!roles.contains("SALON_OWNER") && !roles.contains("ROLE_SALON_OWNER")) {
            roles.add("SALON_OWNER");
        }
        return roles;
    }

    private String issueToken(User user, HttpServletRequest httpRequest) {
        AuthSessionContext context = authSessionService.resolveContext(httpRequest);
        AuthResponseDTO session = authSessionService.createSession(user, context, httpRequest, ServletResponses.current());
        return session.getAccessToken();
    }

    private OnboardingWorkspaceResponse toResponse(BookslotWorkspace workspace, String accessToken) {
        return new OnboardingWorkspaceResponse()
                .setWorkspace(WorkspaceAdminDto.fromEntity(workspace))
                .setAccessToken(accessToken);
    }

    private static final class Lookup {
        private BookslotWorkspaceClaim claim;
        private BookslotWorkspace workspace;
    }
}
