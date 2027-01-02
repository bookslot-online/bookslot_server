package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.WorkspaceSettingsDto;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceSettingsService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/bookslot/admin/workspaces/{workspaceId}/notifications")
@RequiredArgsConstructor
public class BookslotAdminNotificationsRestController {

    private final BookslotWorkspaceSettingsService settingsService;

    @PostMapping("/mock-send")
    public WorkspaceSettingsDto mockSend(
            @PathVariable String workspaceId,
            @RequestBody MockSendRequest request) {
        return settingsService.appendMockNotification(workspaceId, request.getChannel(), request.getMessage());
    }

    @Getter
    @Setter
    public static class MockSendRequest {
        private String channel;
        private String message;
    }
}