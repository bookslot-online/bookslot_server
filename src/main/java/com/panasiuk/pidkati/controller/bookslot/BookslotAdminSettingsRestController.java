package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.WorkspaceSettingsDto;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/bookslot/admin/workspaces/{workspaceId}/settings")
@RequiredArgsConstructor
public class BookslotAdminSettingsRestController {

    private final BookslotWorkspaceSettingsService settingsService;

    @GetMapping
    public WorkspaceSettingsDto get(@PathVariable String workspaceId) {
        return settingsService.getOrCreate(workspaceId);
    }

    @PatchMapping
    public WorkspaceSettingsDto patch(@PathVariable String workspaceId, @RequestBody WorkspaceSettingsDto body) {
        return settingsService.patch(workspaceId, body);
    }
}