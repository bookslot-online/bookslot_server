package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.OwnerCopyLocaleTranslateRequest;
import com.panasiuk.pidkati.dto.bookslot.OwnerCopyLocaleTranslateResponse;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.exception.TranslationPolicyRequiredException;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslationService;
import com.panasiuk.pidkati.service.bookslot.i18n.WorkspaceTranslateAllService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
public class BookslotAdminWorkspaceService {

    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final OwnerCopyTranslationService ownerCopyTranslationService;
    private final WorkspaceTranslateAllService workspaceTranslateAllService;

    public WorkspaceAdminDto get(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return WorkspaceAdminDto.fromEntity(load(workspaceId));
    }

    public OwnerCopyLocaleTranslateResponse translateLocale(String workspaceId, OwnerCopyLocaleTranslateRequest request) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspace workspace = load(workspaceId);
        OwnerCopyLocaleTranslateResponse response = ownerCopyTranslationService.translateLocale(workspace, request);
        if (Boolean.TRUE.equals(request.getRememberRetranslatePolicy())) {
            workspaceRepository.save(workspace);
        }
        return response;
    }

    public WorkspaceAdminDto patch(String workspaceId, WorkspaceAdminDto patch) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspace w = load(workspaceId);
        OwnerCopyTranslationService.CopyPersistResult copy =
                ownerCopyTranslationService.persistWorkspaceSource(w, patch);
        if (patch.getCity() != null) {
            w.setCity(patch.getCity().trim());
        }
        if (patch.getAddressLine() != null) {
            w.setAddressLine(patch.getAddressLine().trim());
        }
        if (patch.getMapsPlaceId() != null) {
            String placeId = patch.getMapsPlaceId().trim();
            w.setMapsPlaceId(placeId.isEmpty() ? null : placeId);
        }
        if (patch.getPhoneE164() != null) {
            w.setPhoneE164(patch.getPhoneE164().trim());
        }
        if (patch.getInstagramHandle() != null) {
            w.setInstagramHandle(patch.getInstagramHandle().trim());
        }
        if (patch.getFacebookHandle() != null) {
            w.setFacebookHandle(patch.getFacebookHandle().trim());
        }
        if (patch.getTiktokHandle() != null) {
            w.setTiktokHandle(patch.getTiktokHandle().trim());
        }
        if (patch.getYoutubeHandle() != null) {
            w.setYoutubeHandle(patch.getYoutubeHandle().trim());
        }
        if (patch.getPinterestHandle() != null) {
            w.setPinterestHandle(patch.getPinterestHandle().trim());
        }
        if (patch.getTelegramHandle() != null) {
            w.setTelegramHandle(patch.getTelegramHandle().trim());
        }
        if (patch.getThreadsHandle() != null) {
            w.setThreadsHandle(patch.getThreadsHandle().trim());
        }
        if (patch.getXHandle() != null) {
            w.setXHandle(patch.getXHandle().trim());
        }
        if (patch.getWhatsappHandle() != null) {
            w.setWhatsappHandle(patch.getWhatsappHandle().trim());
        }
        if (patch.getLogoAssetPath() != null) {
            w.setLogoAssetPath(patch.getLogoAssetPath());
        }
        if (patch.getHeroAssetPaths() != null) {
            List<String> previousPaths = w.resolvedHeroAssetPaths();
            List<HeroSlideLayout> previousLayouts = w.getHeroSlideLayouts();
            applyHeroPaths(w, patch.getHeroAssetPaths());
            if (patch.getHeroSlideLayouts() != null) {
                w.setHeroSlideLayouts(BookslotHeroSlideLayouts.align(w.resolvedHeroAssetPaths(), patch.getHeroSlideLayouts()));
            } else {
                w.setHeroSlideLayouts(BookslotHeroSlideLayouts.remapByPath(
                        previousPaths, previousLayouts, w.resolvedHeroAssetPaths()));
            }
        } else if (patch.getHeroAssetPath() != null) {
            List<String> previousPaths = w.resolvedHeroAssetPaths();
            List<HeroSlideLayout> previousLayouts = w.getHeroSlideLayouts();
            applyHeroPaths(w, List.of(patch.getHeroAssetPath()));
            if (patch.getHeroSlideLayouts() != null) {
                w.setHeroSlideLayouts(BookslotHeroSlideLayouts.align(w.resolvedHeroAssetPaths(), patch.getHeroSlideLayouts()));
            } else {
                w.setHeroSlideLayouts(BookslotHeroSlideLayouts.remapByPath(
                        previousPaths, previousLayouts, w.resolvedHeroAssetPaths()));
            }
        } else if (patch.getHeroSlideLayouts() != null) {
            w.setHeroSlideLayouts(BookslotHeroSlideLayouts.align(w.resolvedHeroAssetPaths(), patch.getHeroSlideLayouts()));
        }
        if (patch.getAccentColorHex() != null) {
            w.setAccentColorHex(patch.getAccentColorHex());
        }
        applyOptionalAccentHex(patch.getAccentColorHexLight(), w::setAccentColorHexLight);
        applyOptionalAccentHex(patch.getAccentColorHexDark(), w::setAccentColorHexDark);
        applyOptionalAccentHex(patch.getAccentForegroundHexLight(), w::setAccentForegroundHexLight);
        applyOptionalAccentHex(patch.getAccentForegroundHexDark(), w::setAccentForegroundHexDark);
        if (patch.getHeroKickerEnabled() != null) {
            w.setHeroKickerEnabled(patch.getHeroKickerEnabled());
        }
        if (patch.getHeroHintEnabled() != null) {
            w.setHeroHintEnabled(patch.getHeroHintEnabled());
        }
        if (patch.getHeroTaglineEnabled() != null) {
            w.setHeroTaglineEnabled(patch.getHeroTaglineEnabled());
        }
        if (patch.getHeroTextMode() != null) {
            w.setHeroTextMode(BookslotHeroTextStyle.sanitizeMode(patch.getHeroTextMode()));
        }
        if (patch.getHeroTextSize() != null) {
            w.setHeroTextSize(BookslotHeroTextStyle.sanitizeSize(patch.getHeroTextSize()));
        }
        if (patch.getHeroTextColor() != null) {
            String mode = patch.getHeroTextMode() != null ? patch.getHeroTextMode() : w.getHeroTextMode();
            w.setHeroTextColor(BookslotHeroTextStyle.sanitizeColor(patch.getHeroTextColor(), mode));
        }
        if (patch.getHeroCopyX() != null) {
            w.setHeroCopyX(BookslotHeroTextStyle.sanitizeCopyPercent(patch.getHeroCopyX(), BookslotHeroTextStyle.DEFAULT_COPY_X));
        }
        if (patch.getHeroCopyY() != null) {
            w.setHeroCopyY(BookslotHeroTextStyle.sanitizeCopyPercent(patch.getHeroCopyY(), BookslotHeroTextStyle.DEFAULT_COPY_Y));
        }
        if (patch.getIanaTimeZone() != null) {
            w.setIanaTimeZone(patch.getIanaTimeZone());
        }
        if (patch.getWeeklyHours() != null) {
            w.setWeeklyHours(patch.getWeeklyHours());
        }
        if (patch.getPublished() != null) {
            w.setPublished(patch.getPublished());
        }
        if (patch.getDefaultCurrency() != null) {
            try {
                w.setDefaultCurrency(BookslotCurrency.requireIso(patch.getDefaultCurrency()));
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
            }
        }
        if (patch.getServiceCatalogEnabled() != null) {
            w.setServiceCatalogEnabled(patch.getServiceCatalogEnabled());
        }
        if (patch.getServiceCatalogMinCount() != null) {
            w.setServiceCatalogMinCount(BookslotServiceCatalogLayout.sanitizeMinCount(patch.getServiceCatalogMinCount()));
        }
        if (patch.getServiceCatalogDetailSize() != null) {
            w.setServiceCatalogDetailSize(BookslotServiceCatalogLayout.sanitizeDetailSize(patch.getServiceCatalogDetailSize()));
        }
        WorkspaceAdminDto saved = WorkspaceAdminDto.fromEntity(workspaceRepository.save(w));
        if (copy.policyRequired()) {
            throw new TranslationPolicyRequiredException();
        }
        if (copy.needsTranslation()) {
            workspaceTranslateAllService.enqueueProfile(workspaceId);
            saved.setTranslationQueued(true);
        }
        return saved;
    }

    public WorkspaceAdminDto setLogoAsset(String workspaceId, String path) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspace w = load(workspaceId);
        w.setLogoAssetPath(path);
        return WorkspaceAdminDto.fromEntity(workspaceRepository.save(w));
    }

    public WorkspaceAdminDto addHeroAsset(String workspaceId, String path) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspace w = load(workspaceId);
        List<String> previousPaths = w.resolvedHeroAssetPaths();
        List<HeroSlideLayout> previousLayouts = w.getHeroSlideLayouts();
        List<String> paths = new ArrayList<>(previousPaths);
        if (!paths.contains(path)) {
            paths.add(path);
        }
        applyHeroPaths(w, paths);
        w.setHeroSlideLayouts(BookslotHeroSlideLayouts.remapByPath(previousPaths, previousLayouts, paths));
        return WorkspaceAdminDto.fromEntity(workspaceRepository.save(w));
    }

    private static void applyHeroPaths(BookslotWorkspace w, List<String> incoming) {
        List<String> paths = incoming == null ? List.of() : incoming.stream()
                .filter(path -> path != null && !path.isBlank())
                .toList();
        w.setHeroAssetPaths(new ArrayList<>(paths));
        w.setHeroAssetPath(paths.isEmpty() ? null : paths.get(0));
    }

    private BookslotWorkspace load(String workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }

    private static void applyOptionalAccentHex(String raw, Consumer<String> setter) {
        if (raw == null) {
            return;
        }
        String normalized = BookslotAccentColors.sanitizeOptionalHex(raw);
        if (normalized == null) {
            return;
        }
        setter.accept(normalized.isEmpty() ? null : normalized);
    }
}