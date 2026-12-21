package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.BillingCheckoutResponse;
import com.panasiuk.pidkati.dto.bookslot.BillingReturnUrlRequest;
import com.panasiuk.pidkati.dto.bookslot.BookslotBillingDto;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bookslot/admin/billing")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminBillingRestController {

    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotBillingService billingService;

    @GetMapping
    public BookslotBillingDto get(@RequestParam(required = false) String workspaceId) {
        String id = workspaceGuard.requireAccessibleWorkspaceId(workspaceId);
        return billingService.getOrCreateForWorkspace(id);
    }

    @PostMapping("/checkout")
    public BillingCheckoutResponse checkout(
            @RequestParam(required = false) String workspaceId,
            @RequestBody BillingReturnUrlRequest body) {
        User user = workspaceGuard.requireCurrentUser();
        String id = workspaceGuard.requireAccessibleWorkspaceId(workspaceId);
        String url = billingService.createCheckout(
                user,
                id,
                body == null ? null : body.getSuccessUrl(),
                body == null ? null : body.getCancelUrl());
        return new BillingCheckoutResponse().setUrl(url);
    }

    @PostMapping("/portal")
    public BillingCheckoutResponse portal(
            @RequestParam(required = false) String workspaceId,
            @RequestBody BillingReturnUrlRequest body) {
        User user = workspaceGuard.requireCurrentUser();
        String id = workspaceGuard.requireAccessibleWorkspaceId(workspaceId);
        String url = billingService.createPortal(user, id, body == null ? null : body.getReturnUrl());
        return new BillingCheckoutResponse().setUrl(url);
    }
}
