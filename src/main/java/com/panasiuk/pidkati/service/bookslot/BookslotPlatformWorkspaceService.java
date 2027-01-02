package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreatePlatformWorkspaceRequest;
import com.panasiuk.pidkati.dto.bookslot.IssueClaimTokenResponse;
import com.panasiuk.pidkati.dto.bookslot.OnboardingPublishResponse;
import com.panasiuk.pidkati.dto.bookslot.PlatformWorkspaceDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotClaimStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceClaim;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceClaimRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotPlatformWorkspaceService {

    public static final Duration CLAIM_TTL = Duration.ofDays(14);

    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotWorkspaceClaimRepository claimRepository;
    private final BookslotHostLabelService hostLabelService;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotWorkspaceContentsPurge workspaceContentsPurge;
    private final Clock clock;

    public PlatformWorkspaceDto create(CreatePlatformWorkspaceRequest request) {
        User admin = requirePlatformAdmin();
        String requested = hostLabelService.normalize(request == null ? null : request.getHostLabel());
        var availability = hostLabelService.availability(requested);
        if (!availability.isAvailable()) {
            if ("taken".equals(availability.getReason())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "host_label_taken");
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "host_label_" + availability.getReason());
        }

        Map<String, String> titles = new LinkedHashMap<>();
        String name = request == null ? null : StringUtils.trimToNull(request.getDisplayName());
        if (name != null) {
            titles.put("uk", name);
            titles.put("en", name);
        }

        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws_" + requested)
                .setHostLabel(requested)
                .setDefaultCurrency(BookslotCurrency.sanitizeOrDefault(
                        request == null ? null : request.getDefaultCurrency()))
                .setHeroTaglineEnabled(false)
                .setPublished(false)
                .setClaimStatus(BookslotClaimStatus.UNCLAIMED)
                .setProvisionedByUserId(admin.getLogin())
                .setTitlesByLocale(titles)
                .setCity(request == null ? null : StringUtils.trimToNull(request.getCity()))
                .setWeeklyHours(defaultWeeklyHours());
        try {
            workspace = workspaceRepository.save(workspace);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "host_label_taken");
        }
        return toDto(workspace);
    }

    public List<PlatformWorkspaceDto> list() {
        requirePlatformAdmin();
        List<BookslotWorkspace> rows = workspaceRepository.findByClaimStatusIn(
                List.of(BookslotClaimStatus.UNCLAIMED, BookslotClaimStatus.CLAIMED));
        List<PlatformWorkspaceDto> out = new ArrayList<>();
        for (BookslotWorkspace workspace : rows) {
            out.add(toDto(workspace));
        }
        return out;
    }

    public IssueClaimTokenResponse issueToken(String workspaceId) {
        requirePlatformAdmin();
        BookslotWorkspace workspace = loadUnclaimed(workspaceId);
        Instant now = Instant.now(clock);
        for (BookslotWorkspaceClaim existing :
                claimRepository.findByWorkspaceIdAndConsumedAtIsNullOrderByExpiresAtDesc(workspaceId)) {
            existing.setConsumedAt(now);
            existing.setIssuedToken(null);
            claimRepository.save(existing);
        }
        String raw = BookslotClaimTokens.randomToken();
        Instant expiresAt = now.plus(CLAIM_TTL);
        BookslotWorkspaceClaim claim = new BookslotWorkspaceClaim()
                .setId("clm_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12))
                .setWorkspaceId(workspaceId)
                .setTokenHash(BookslotClaimTokens.sha256Hex(raw))
                .setIssuedToken(raw)
                .setExpiresAt(expiresAt)
                .setProvisionedByUserId(workspace.getProvisionedByUserId());
        claimRepository.save(claim);
        return new IssueClaimTokenResponse()
                .setToken(raw)
                .setExpiresAt(expiresAt)
                .setWorkspaceId(workspaceId)
                .setHostLabel(workspace.getHostLabel());
    }

    public OnboardingPublishResponse publish(String workspaceId) {
        requirePlatformAdmin();
        BookslotWorkspace workspace = loadUnclaimed(workspaceId);
        if (workspace.isPublished()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already_published");
        }
        List<BookslotTreatment> treatments = treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(workspaceId);
        boolean hasValid = treatments.stream().anyMatch(this::hasTitleAndPrice);
        if (!hasValid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "treatments_required");
        }
        workspace.setPublished(true);
        workspaceRepository.save(workspace);
        for (BookslotTreatment treatment : treatments) {
            treatment.setPublished(true);
            treatmentRepository.save(treatment);
        }
        return new OnboardingPublishResponse()
                .setHostLabel(workspace.getHostLabel())
                .setWorkspaceId(workspace.getId())
                .setPublished(true);
    }

    public void deleteUnclaimed(String workspaceId) {
        requirePlatformAdmin();
        BookslotWorkspace workspace = loadUnclaimed(workspaceId);
        workspaceContentsPurge.purge(workspace.getId());
    }

    private User requirePlatformAdmin() {
        User user = workspaceGuard.requireCurrentUser();
        if (!workspaceGuard.isPlatformAdmin(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "forbidden");
        }
        return user;
    }

    private BookslotWorkspace loadUnclaimed(String workspaceId) {
        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
        if (!BookslotClaimStatus.isUnclaimed(workspace.getClaimStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already_claimed");
        }
        return workspace;
    }

    private PlatformWorkspaceDto toDto(BookslotWorkspace workspace) {
        Instant now = Instant.now(clock);
        PlatformWorkspaceDto dto = new PlatformWorkspaceDto()
                .setWorkspace(WorkspaceAdminDto.fromEntity(workspace))
                .setClaimStatus(workspace.getClaimStatus())
                .setClaimedAt(workspace.getClaimedAt());
        List<BookslotWorkspaceClaim> live =
                claimRepository.findByWorkspaceIdAndConsumedAtIsNullOrderByExpiresAtDesc(workspace.getId());
        if (!live.isEmpty()) {
            BookslotWorkspaceClaim claim = live.get(0);
            dto.setTokenExpiresAt(claim.getExpiresAt());
            boolean expired = claim.getExpiresAt() == null || !claim.getExpiresAt().isAfter(now);
            dto.setTokenExpired(expired);
            if (!expired) {
                dto.setToken(claim.getIssuedToken());
            }
        } else if (BookslotClaimStatus.isUnclaimed(workspace.getClaimStatus())) {
            dto.setTokenExpired(true);
        }
        return dto;
    }

    static List<WeeklyHourBlock> defaultWeeklyHours() {
        List<WeeklyHourBlock> hours = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            WeeklyHourBlock block = new WeeklyHourBlock().setDayOfWeek(day);
            if (day <= 5) {
                block.setOpensAt("09:00").setClosesAt("18:00");
            } else {
                block.setClosed(true);
            }
            hours.add(block);
        }
        return hours;
    }

    private boolean hasTitleAndPrice(BookslotTreatment treatment) {
        boolean titled = treatment.getTitlesByLocale() != null
                && treatment.getTitlesByLocale().values().stream()
                .anyMatch(v -> v != null && !v.isBlank());
        return titled && treatment.getPriceMinorUnits() > 0;
    }
}
