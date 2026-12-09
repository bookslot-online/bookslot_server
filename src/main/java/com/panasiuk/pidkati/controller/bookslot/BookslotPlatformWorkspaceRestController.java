package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreatePlatformWorkspaceRequest;
import com.panasiuk.pidkati.dto.bookslot.IssueClaimTokenResponse;
import com.panasiuk.pidkati.dto.bookslot.OnboardingPublishRequest;
import com.panasiuk.pidkati.dto.bookslot.OnboardingPublishResponse;
import com.panasiuk.pidkati.dto.bookslot.PlatformWorkspaceDto;
import com.panasiuk.pidkati.service.bookslot.BookslotPlatformWorkspaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/bookslot/platform/workspaces")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN')")
public class BookslotPlatformWorkspaceRestController {

    private final BookslotPlatformWorkspaceService platformWorkspaceService;

    @PostMapping
    public PlatformWorkspaceDto create(@RequestBody CreatePlatformWorkspaceRequest body) {
        return platformWorkspaceService.create(body);
    }

    @GetMapping
    public List<PlatformWorkspaceDto> list() {
        return platformWorkspaceService.list();
    }

    @PostMapping("/{id}/claim-tokens")
    public IssueClaimTokenResponse issueToken(@PathVariable("id") String id) {
        return platformWorkspaceService.issueToken(id);
    }

    @PostMapping("/{id:[^:]+}:publish")
    public OnboardingPublishResponse publish(
            @PathVariable("id") String id,
            @RequestBody(required = false) OnboardingPublishRequest body) {
        Instant acceptedAt = body == null ? null : body.getContentResponsibilityAcceptedAt();
        return platformWorkspaceService.publish(id, acceptedAt);
    }
}
