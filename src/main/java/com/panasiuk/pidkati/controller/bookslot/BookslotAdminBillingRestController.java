package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.BookslotBillingDto;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/bookslot/admin/billing")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminBillingRestController {

    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotBillingService billingService;

    @GetMapping
    public BookslotBillingDto get() {
        User user = workspaceGuard.requireCurrentUser();
        String workspaceId = workspaceGuard.workspaceIdFromUser(user);
        if (workspaceId == null || workspaceId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found");
        }
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return billingService.getOrCreateForWorkspace(workspaceId);
    }
}
