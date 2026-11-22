package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookslotAdminWorkspaceService {

    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final OwnerCopyTranslationService ownerCopyTranslationService;

    public WorkspaceAdminDto get(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return WorkspaceAdminDto.fromEntity(load(workspaceId));
    }

    public WorkspaceAdminDto patch(String workspaceId, WorkspaceAdminDto patch) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspace w = load(workspaceId);
        ownerCopyTranslationService.applyWorkspace(w, patch);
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
        if (patch.getXHandle() != null) {
            w.setXHandle(patch.getXHandle().trim());
        }
        if (patch.getLogoAssetPath() != null) {
            w.setLogoAssetPath(patch.getLogoAssetPath());
        }
        if (patch.getHeroAssetPaths() != null) {
            applyHeroPaths(w, patch.getHeroAssetPaths());
        } else if (patch.getHeroAssetPath() != null) {
            applyHeroPaths(w, List.of(patch.getHeroAssetPath()));
        }
        if (patch.getAccentColorHex() != null) {
            w.setAccentColorHex(patch.getAccentColorHex());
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
        return WorkspaceAdminDto.fromEntity(workspaceRepository.save(w));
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
        List<String> paths = w.resolvedHeroAssetPaths();
        if (!paths.contains(path)) {
            paths.add(path);
        }
        applyHeroPaths(w, paths);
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
}