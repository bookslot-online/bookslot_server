package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateOnboardingWorkspaceRequest;
import com.panasiuk.pidkati.dto.bookslot.OnboardingPublishRequest;
import com.panasiuk.pidkati.dto.bookslot.OnboardingPublishResponse;
import com.panasiuk.pidkati.dto.bookslot.OnboardingWorkspaceResponse;
import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentsBatchDto;
import com.panasiuk.pidkati.service.bookslot.BookslotOnboardingService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/bookslot/onboarding/workspaces")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class BookslotOnboardingRestController {

    private final BookslotOnboardingService onboardingService;

    @PostMapping
    public OnboardingWorkspaceResponse create(
            @RequestBody CreateOnboardingWorkspaceRequest body,
            HttpServletRequest request) {
        return onboardingService.create(body, request);
    }

    @PutMapping("/{id}/treatments")
    public List<TreatmentAdminDto> replaceTreatments(
            @PathVariable("id") String id,
            @RequestBody TreatmentsBatchDto body) {
        return onboardingService.replaceTreatments(id, body);
    }

    @PostMapping("/{id:[^:]+}:publish")
    public OnboardingPublishResponse publish(
            @PathVariable("id") String id,
            @RequestBody(required = false) OnboardingPublishRequest body) {
        Instant acceptedAt = body == null ? null : body.getContentResponsibilityAcceptedAt();
        return onboardingService.publish(id, acceptedAt);
    }
}
