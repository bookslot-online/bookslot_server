package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateOnboardingWorkspaceRequest;
import com.panasiuk.pidkati.dto.bookslot.HostLabelAvailabilityDto;
import com.panasiuk.pidkati.dto.bookslot.OnboardingPublishResponse;
import com.panasiuk.pidkati.dto.bookslot.OnboardingWorkspaceResponse;
import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentsBatchDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslationService;
import com.panasiuk.pidkati.service.bookslot.i18n.RetranslatePolicy;
import com.panasiuk.pidkati.service.bookslot.i18n.WorkspaceTranslateAllService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.security.auth.ServletResponses;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotOnboardingService {

    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotHostLabelService hostLabelService;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final UserRepository userRepository;
    private final AuthSessionService authSessionService;
    private final OwnerCopyTranslationService ownerCopyTranslationService;
    private final WorkspaceTranslateAllService workspaceTranslateAllService;
    private final BookslotBillingService billingService;

    public OnboardingWorkspaceResponse create(CreateOnboardingWorkspaceRequest request, HttpServletRequest httpRequest) {
        User user = workspaceGuard.requireCurrentUser();
        String requested = hostLabelService.normalize(request == null ? null : request.getHostLabel());
        String boundId = workspaceGuard.workspaceIdFromUser(user);
        if (boundId != null && !boundId.isBlank()) {
            BookslotWorkspace existing = workspaceRepository.findById(boundId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
            if (!requested.equals(existing.getHostLabel())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "workspace_already_exists");
            }
            return toCreateResponse(existing, issueToken(user, httpRequest));
        }

        HostLabelAvailabilityDto availability = hostLabelService.availability(requested);
        if (!availability.isAvailable()) {
            if ("taken".equals(availability.getReason())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "host_label_taken");
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "host_label_" + availability.getReason());
        }

        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws_" + requested)
                .setHostLabel(requested)
                .setDefaultCurrency(BookslotCurrency.sanitizeOrDefault(request == null ? null : request.getDefaultCurrency()))
                .setHeroTaglineEnabled(false)
                .setPublished(false)
                .setOwnerUserId(user.getLogin());
        try {
            workspace = workspaceRepository.save(workspace);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "host_label_taken");
        }

        Map<String, Object> params = user.getParameters() == null
                ? new HashMap<>()
                : new HashMap<>(user.getParameters());
        params.put("workspaceId", workspace.getId());
        params.put("hostLabel", workspace.getHostLabel());
        user.setParameters(params);
        user.setRoles(ensureSalonOwner(user.getRoles()));
        userRepository.save(user);

        return toCreateResponse(workspace, issueToken(user, httpRequest));
    }

    public List<TreatmentAdminDto> replaceTreatments(String workspaceId, TreatmentsBatchDto batch) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspace workspace = rejectIfPublished(ensureWorkspace(workspaceId));
        Set<String> ownedIds = new HashSet<>();
        for (BookslotTreatment existing : treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(workspaceId)) {
            if (existing.getId() != null && !existing.getId().isBlank()) {
                ownedIds.add(existing.getId());
            }
        }
        treatmentRepository.deleteByWorkspaceId(workspaceId);
        List<TreatmentAdminDto> incoming = batch == null || batch.getTreatments() == null
                ? List.of()
                : batch.getTreatments();
        String sourceLocale = StringUtils.trimToNull(batch == null ? null : batch.getSourceLocale());
        String previousSource = workspace.getContentSourceLocale();
        List<TreatmentAdminDto> saved = new ArrayList<>();
        List<String> queuedIds = new ArrayList<>();
        int index = 0;
        for (TreatmentAdminDto dto : incoming) {
            String requestedId = dto.getId();
            if (requestedId == null || requestedId.isBlank() || !ownedIds.contains(requestedId)) {
                dto.setId(mintTreatmentId());
            }
            dto.setWorkspaceId(workspaceId);
            dto.setPublished(false);
            try {
                dto.setCurrency(BookslotCurrency.optionalOverride(dto.getCurrency()));
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
            }
            if (dto.getSortIndex() == 0) {
                dto.setSortIndex(++index);
            }
            BookslotAdminTreatmentService.applyPricing(dto);
            BookslotTreatment entity = dto.toEntity();
            if (sourceLocale != null) {
                dto.setSourceLocale(sourceLocale);
                dto.setRetranslatePolicy(RetranslatePolicy.REPLACE_AUTO.name());
                entity.setTitlesByLocale(new LinkedHashMap<>());
                entity.setDescriptionsByLocale(new LinkedHashMap<>());
                entity.setCategoriesByLocale(new LinkedHashMap<>());
                OwnerCopyTranslationService.CopyPersistResult copy =
                        ownerCopyTranslationService.persistTreatmentSource(entity, dto, workspace);
                if (copy.needsTranslation()) {
                    queuedIds.add(entity.getId());
                }
            }
            saved.add(TreatmentAdminDto.fromEntity(treatmentRepository.save(entity)));
        }
        if (!Objects.equals(previousSource, workspace.getContentSourceLocale())) {
            workspaceRepository.save(workspace);
        }
        if (!queuedIds.isEmpty()) {
            workspaceTranslateAllService.enqueueTreatments(workspaceId, queuedIds);
        }
        return saved;
    }

    public OnboardingPublishResponse publish(String workspaceId, Instant contentResponsibilityAcceptedAt) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspace workspace = rejectIfPublished(ensureWorkspace(workspaceId));
        if (contentResponsibilityAcceptedAt == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "content_responsibility_required");
        }
        List<BookslotTreatment> treatments = treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(workspaceId);
        boolean hasValid = treatments.stream().anyMatch(this::hasTitleAndPrice);
        if (!hasValid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "treatments_required");
        }
        workspace.setContentResponsibilityAcceptedAt(contentResponsibilityAcceptedAt);
        workspace.setPublished(true);
        workspaceRepository.save(workspace);
        billingService.startTrialIfAbsent(workspace);
        for (BookslotTreatment treatment : treatments) {
            treatment.setPublished(true);
            treatmentRepository.save(treatment);
        }
        return new OnboardingPublishResponse()
                .setHostLabel(workspace.getHostLabel())
                .setWorkspaceId(workspace.getId())
                .setPublished(true);
    }

    private static String mintTreatmentId() {
        return "trt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private boolean hasTitleAndPrice(BookslotTreatment treatment) {
        boolean titled = treatment.getTitlesByLocale() != null
                && treatment.getTitlesByLocale().values().stream()
                .anyMatch(v -> v != null && !v.isBlank());
        return titled && treatment.getPriceMinorUnits() > 0;
    }

    private BookslotWorkspace ensureWorkspace(String workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }

    private BookslotWorkspace rejectIfPublished(BookslotWorkspace workspace) {
        if (workspace.isPublished()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already_published");
        }
        return workspace;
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

    private OnboardingWorkspaceResponse toCreateResponse(BookslotWorkspace workspace, String accessToken) {
        return new OnboardingWorkspaceResponse()
                .setWorkspace(WorkspaceAdminDto.fromEntity(workspace))
                .setAccessToken(accessToken);
    }
}
