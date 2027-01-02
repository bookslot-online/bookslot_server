package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.dto.bookslot.ClaimWorkspaceRequest;
import com.panasiuk.pidkati.dto.bookslot.ContentReportRequestDto;
import com.panasiuk.pidkati.dto.bookslot.CreateReservationRequestDto;
import com.panasiuk.pidkati.dto.bookslot.HostLabelAvailabilityDto;
import com.panasiuk.pidkati.dto.bookslot.OnboardingWorkspaceResponse;
import com.panasiuk.pidkati.dto.bookslot.PrivacyDeletionRequestDto;
import com.panasiuk.pidkati.dto.bookslot.PublicAvailabilityDto;
import com.panasiuk.pidkati.dto.bookslot.PublicClaimDto;
import com.panasiuk.pidkati.dto.bookslot.PublicIntakeAckDto;
import com.panasiuk.pidkati.dto.bookslot.ReservationPublicDto;
import com.panasiuk.pidkati.dto.bookslot.StorefrontPublicDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentPublicDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspacePublicDto;
import com.panasiuk.pidkati.service.bookslot.BookslotAvailabilityService;
import com.panasiuk.pidkati.service.bookslot.BookslotClaimService;
import com.panasiuk.pidkati.service.bookslot.BookslotContentReportService;
import com.panasiuk.pidkati.service.bookslot.BookslotHostLabelService;
import com.panasiuk.pidkati.service.bookslot.BookslotPortfolioUploadService;
import com.panasiuk.pidkati.service.bookslot.BookslotPrivacyDeletionService;
import com.panasiuk.pidkati.service.bookslot.BookslotReservationService;
import com.panasiuk.pidkati.service.bookslot.BookslotStorefrontService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/bookslot/public")
@RequiredArgsConstructor
public class BookslotPublicRestController {

    private final BookslotStorefrontService storefrontService;
    private final BookslotReservationService reservationService;
    private final BookslotAvailabilityService availabilityService;
    private final BookslotHostLabelService hostLabelService;
    private final BookslotPortfolioUploadService portfolioUploadService;
    private final BookslotClaimService claimService;
    private final BookslotPrivacyDeletionService privacyDeletionService;
    private final BookslotContentReportService contentReportService;
    private final DeviceUtils deviceUtils;

    @GetMapping("/host-labels/{label}/available")
    public HostLabelAvailabilityDto hostLabelAvailable(@PathVariable String label) {
        return hostLabelService.availability(label);
    }

    @GetMapping("/workspaces/by-host/{hostLabel}")
    public WorkspacePublicDto workspaceByHost(@PathVariable String hostLabel) {
        return storefrontService.workspaceByHost(hostLabel);
    }

    @GetMapping("/storefront")
    public StorefrontPublicDto storefront(@RequestParam String workspaceId) {
        return storefrontService.storefront(workspaceId);
    }

    @GetMapping("/portfolio-files/{workspaceId}/{filename}")
    public ResponseEntity<Resource> portfolioFile(
            @PathVariable String workspaceId,
            @PathVariable String filename) {
        Resource file = portfolioUploadService.load(workspaceId, filename);
        MediaType type = MediaType.IMAGE_JPEG;
        if (filename.endsWith(".png")) type = MediaType.IMAGE_PNG;
        if (filename.endsWith(".webp")) type = MediaType.parseMediaType("image/webp");
        if (filename.endsWith(".svg")) type = MediaType.parseMediaType("image/svg+xml");
        if (filename.endsWith(".gif")) type = MediaType.IMAGE_GIF;
        if (filename.endsWith(".mp4")) type = MediaType.parseMediaType("video/mp4");
        if (filename.endsWith(".webm")) type = MediaType.parseMediaType("video/webm");
        if (filename.endsWith(".mov")) type = MediaType.parseMediaType("video/quicktime");
        return ResponseEntity.ok().contentType(type).body(file);
    }

    @GetMapping("/treatments")
    public List<TreatmentPublicDto> treatments(@RequestParam String workspaceId) {
        return storefrontService.treatments(workspaceId);
    }

    @GetMapping("/availability")
    public PublicAvailabilityDto availability(
            @RequestParam String workspaceId,
            @RequestParam String treatmentId,
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(required = false) Integer durationMinutes) {
        return availabilityService.slots(workspaceId, treatmentId, LocalDate.parse(from), LocalDate.parse(to),
                durationMinutes);
    }

    @PostMapping("/reservations:request")
    public ReservationPublicDto requestReservation(@RequestBody CreateReservationRequestDto request) {
        return reservationService.requestReservation(request);
    }

    @GetMapping("/claim/{token}")
    public PublicClaimDto inspectClaim(@PathVariable String token) {
        return claimService.inspect(token);
    }

    @PostMapping("/workspaces:claim")
    @PreAuthorize("isAuthenticated()")
    public OnboardingWorkspaceResponse claimWorkspace(
            @RequestBody ClaimWorkspaceRequest body,
            HttpServletRequest request) {
        return claimService.claim(
                body == null ? null : body.getToken(),
                body == null ? null : body.getContentResponsibilityAcceptedAt(),
                request);
    }

    @PostMapping("/privacy-deletion-requests")
    public PublicIntakeAckDto privacyDeletionRequest(
            @RequestBody PrivacyDeletionRequestDto body,
            HttpServletRequest request) {
        return privacyDeletionService.submit(body, deviceUtils.getClientIpAddress(request));
    }

    @PostMapping("/content-reports")
    public PublicIntakeAckDto contentReport(
            @RequestBody ContentReportRequestDto body,
            HttpServletRequest request) {
        return contentReportService.submit(body, deviceUtils.getClientIpAddress(request));
    }
}