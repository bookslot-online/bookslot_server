package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PushSubscriptionDto;
import com.panasiuk.pidkati.service.bookslot.BookslotWebPushService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/bookslot/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminPushSubscriptionRestController {

    private final BookslotWebPushService webPushService;

    @GetMapping("/push-vapid-public-key")
    public Map<String, String> vapidPublicKey() {
        return webPushService.vapidPublicKey();
    }

    @GetMapping("/push-subscriptions")
    public List<PushSubscriptionDto> list(@RequestParam String workspaceId) {
        return webPushService.list(workspaceId);
    }

    @PostMapping("/push-subscriptions")
    public PushSubscriptionDto save(@RequestBody PushSubscriptionDto body) {
        return webPushService.save(body);
    }

    @DeleteMapping("/push-subscriptions/{id}")
    public void delete(@PathVariable String id) {
        webPushService.delete(id);
    }
}
