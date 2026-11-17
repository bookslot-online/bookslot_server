package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.service.bookslot.BookslotAdminWorkspaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bookslot/admin/workspaces")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminWorkspaceRestController {

    private final BookslotAdminWorkspaceService workspaceService;

    @GetMapping("/{workspaceId}")
    public WorkspaceAdminDto get(@PathVariable String workspaceId) {
        return workspaceService.get(workspaceId);
    }

    @PatchMapping("/{workspaceId}")
    public WorkspaceAdminDto patch(@PathVariable String workspaceId, @RequestBody WorkspaceAdminDto body) {
        return workspaceService.patch(workspaceId, body);
    }
}