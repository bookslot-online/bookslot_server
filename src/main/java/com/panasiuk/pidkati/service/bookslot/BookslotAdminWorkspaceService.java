package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class BookslotAdminWorkspaceService {

    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;

    public WorkspaceAdminDto get(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return WorkspaceAdminDto.fromEntity(load(workspaceId));
    }

    public WorkspaceAdminDto patch(String workspaceId, WorkspaceAdminDto patch) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspace w = load(workspaceId);
        if (patch.getTitlesByLocale() != null) {
            w.setTitlesByLocale(patch.getTitlesByLocale());
        }
        if (patch.getTaglineByLocale() != null) {
            w.setTaglineByLocale(patch.getTaglineByLocale());
        }
        if (patch.getAboutByLocale() != null) {
            w.setAboutByLocale(patch.getAboutByLocale());
        }
        if (patch.getCity() != null) {
            w.setCity(patch.getCity().trim());
        }
        if (patch.getPhoneE164() != null) {
            w.setPhoneE164(patch.getPhoneE164().trim());
        }
        if (patch.getInstagramHandle() != null) {
            w.setInstagramHandle(patch.getInstagramHandle().trim());
        }
        if (patch.getLogoAssetPath() != null) {
            w.setLogoAssetPath(patch.getLogoAssetPath());
        }
        if (patch.getHeroAssetPath() != null) {
            w.setHeroAssetPath(patch.getHeroAssetPath());
        }
        if (patch.getAccentColorHex() != null) {
            w.setAccentColorHex(patch.getAccentColorHex());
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
        return WorkspaceAdminDto.fromEntity(workspaceRepository.save(w));
    }

    private BookslotWorkspace load(String workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }
}