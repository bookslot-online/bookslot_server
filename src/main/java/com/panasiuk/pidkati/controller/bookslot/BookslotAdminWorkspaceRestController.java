package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.OwnerCopyLocaleTranslateRequest;
import com.panasiuk.pidkati.dto.bookslot.OwnerCopyLocaleTranslateResponse;
import com.panasiuk.pidkati.dto.bookslot.TranslationJobDto;
import com.panasiuk.pidkati.dto.bookslot.TranslationRunRequest;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.service.bookslot.BookslotAdminWorkspaceService;
import com.panasiuk.pidkati.service.bookslot.BookslotPortfolioUploadService;
import com.panasiuk.pidkati.service.bookslot.i18n.PaidAiRateLimiter;
import com.panasiuk.pidkati.service.bookslot.i18n.WorkspaceTranslateAllService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/bookslot/admin/workspaces")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminWorkspaceRestController {

    private final BookslotAdminWorkspaceService workspaceService;
    private final BookslotPortfolioUploadService uploadService;
    private final WorkspaceTranslateAllService workspaceTranslateAllService;
    private final PaidAiRateLimiter paidAiRateLimiter;
    private final DeviceUtils deviceUtils;

    @GetMapping("/{workspaceId}")
    public WorkspaceAdminDto get(@PathVariable String workspaceId) {
        return workspaceService.get(workspaceId);
    }

    @PatchMapping("/{workspaceId}")
    public WorkspaceAdminDto patch(@PathVariable String workspaceId, @RequestBody WorkspaceAdminDto body) {
        return workspaceService.patch(workspaceId, body);
    }

    @PostMapping(value = "/{workspaceId}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public WorkspaceAdminDto uploadLogo(
            @PathVariable String workspaceId,
            @RequestParam MultipartFile file) {
        String path = uploadService.storeFile(workspaceId, file);
        return workspaceService.setLogoAsset(workspaceId, path);
    }

    @PostMapping(value = "/{workspaceId}/hero", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public WorkspaceAdminDto uploadHero(
            @PathVariable String workspaceId,
            @RequestParam MultipartFile file) {
        String path = uploadService.storeFile(workspaceId, file);
        return workspaceService.addHeroAsset(workspaceId, path);
    }

    @PostMapping("/{workspaceId}/translations/locale")
    public OwnerCopyLocaleTranslateResponse translateLocale(
            @PathVariable String workspaceId,
            @RequestBody OwnerCopyLocaleTranslateRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        paidAiRateLimiter.assertMaySpend(auth.getName(), deviceUtils.getClientIpAddress(httpRequest));
        return workspaceService.translateLocale(workspaceId, request);
    }

    @PostMapping("/{workspaceId}/translations/run")
    public TranslationJobDto runTranslations(
            @PathVariable String workspaceId,
            @RequestBody(required = false) TranslationRunRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        paidAiRateLimiter.assertMaySpend(auth.getName(), deviceUtils.getClientIpAddress(httpRequest));
        return workspaceTranslateAllService.run(workspaceId, request);
    }

    @GetMapping("/{workspaceId}/translations/status")
    public TranslationJobDto translationStatus(@PathVariable String workspaceId) {
        return workspaceTranslateAllService.status(workspaceId);
    }
}
