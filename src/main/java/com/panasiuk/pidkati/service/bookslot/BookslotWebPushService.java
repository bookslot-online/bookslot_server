package com.panasiuk.pidkati.service.bookslot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.config.bookslot.BookslotNotificationProperties;
import com.panasiuk.pidkati.dto.bookslot.PushSubscriptionDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPushSubscription;
import com.panasiuk.pidkati.repository.bookslot.BookslotPushSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookslotWebPushService implements BookslotPushSender {

    private final BookslotPushSubscriptionRepository repository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotNotificationProperties notificationProperties;
    private final WebPushClient webPushClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PushSubscriptionDto save(PushSubscriptionDto body) {
        if (body == null || StringUtils.isBlank(body.getWorkspaceId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        if (StringUtils.isBlank(body.getEndpoint())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "endpoint_required");
        }
        workspaceGuard.assertCanAccessWorkspace(body.getWorkspaceId());
        String userId = workspaceGuard.requireCurrentUser().getLogin();
        BookslotPushSubscription entity = repository.findByEndpoint(body.getEndpoint()).orElse(null);
        List<BookslotPushSubscription> existing = repository.findByUserIdAndWorkspaceId(userId, body.getWorkspaceId());
        if (entity == null && !existing.isEmpty()) {
            entity = existing.get(0);
        }
        if (entity == null) {
            entity = new BookslotPushSubscription();
        }
        if (StringUtils.isBlank(entity.getId())) {
            entity.setId("ps_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
            entity.setCreatedAt(Instant.now());
        }
        String keepId = entity.getId();
        for (BookslotPushSubscription extra : existing) {
            if (extra != null && !keepId.equals(extra.getId())) {
                repository.delete(extra);
            }
        }
        entity.setUserId(userId)
                .setWorkspaceId(body.getWorkspaceId())
                .setEndpoint(body.getEndpoint())
                .setP256dh(body.resolvedP256dh())
                .setAuth(body.resolvedAuth())
                .setCreatedAt(Instant.now());
        return PushSubscriptionDto.fromEntity(repository.save(entity));
    }

    public List<PushSubscriptionDto> list(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        String userId = workspaceGuard.requireCurrentUser().getLogin();
        return repository.findByUserIdAndWorkspaceId(userId, workspaceId).stream()
                .map(PushSubscriptionDto::fromEntity)
                .toList();
    }

    public void delete(String id) {
        BookslotPushSubscription entity = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "subscription_not_found"));
        workspaceGuard.assertCanAccessWorkspace(entity.getWorkspaceId());
        String userId = workspaceGuard.requireCurrentUser().getLogin();
        if (!userId.equals(entity.getUserId()) && !workspaceGuard.isPlatformAdmin(workspaceGuard.requireCurrentUser())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "subscription_forbidden");
        }
        repository.delete(entity);
    }

    public Map<String, String> vapidPublicKey() {
        return Map.of("publicKey", StringUtils.defaultString(notificationProperties.getWebpush().getVapidPublicKey()));
    }

    @Override
    public boolean hasActiveSubscription(String userId, String workspaceId) {
        if (StringUtils.isBlank(workspaceId)) {
            return false;
        }
        if (StringUtils.isNotBlank(userId) && repository.existsByUserIdAndWorkspaceId(userId, workspaceId)) {
            return true;
        }
        return repository.existsByWorkspaceId(workspaceId);
    }

    @Override
    public boolean sendNewBooking(String userId, String workspaceId, String title, String body, String calendarUrl) {
        try {
            if (!vapidConfigured()) {
                return false;
            }
            List<BookslotPushSubscription> subscriptions = onePerUser(repository.findByWorkspaceId(workspaceId));
            if (subscriptions.isEmpty()) {
                return false;
            }
            String payload = payloadJson(title, body, calendarUrl);
            boolean delivered = false;
            for (BookslotPushSubscription subscription : subscriptions) {
                try {
                    int status = webPushClient.send(
                            subscription.getEndpoint(),
                            subscription.getP256dh(),
                            subscription.getAuth(),
                            payload);
                    if (status == 404 || status == 410) {
                        repository.delete(subscription);
                    } else if (status >= 200 && status < 300) {
                        delivered = true;
                    }
                } catch (Exception e) {
                    log.warn("Web push delivery failed for {}: {}", subscription.getEndpoint(), e.getMessage());
                }
            }
            return delivered;
        } catch (Exception e) {
            log.warn("Web push send failed for user {} workspace {}: {}", userId, workspaceId, e.getMessage());
            return false;
        }
    }

    private boolean vapidConfigured() {
        BookslotNotificationProperties.Webpush webpush = notificationProperties.getWebpush();
        return webpush != null
                && StringUtils.isNotBlank(webpush.getVapidPublicKey())
                && StringUtils.isNotBlank(webpush.getVapidPrivateKey());
    }

    private String payloadJson(String title, String body, String calendarUrl) {
        try {
            Map<String, String> payload = new LinkedHashMap<>();
            payload.put("title", title == null ? "" : title);
            payload.put("body", body == null ? "" : body);
            payload.put("url", calendarUrl == null ? "" : calendarUrl);
            payload.put("tag", notificationTag(calendarUrl));
            payload.put("brand", "Bookslot");
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            return "{\"title\":\"\",\"body\":\"\",\"url\":\"\",\"tag\":\"bookslot-new-booking\"}";
        }
    }

    private static List<BookslotPushSubscription> onePerUser(List<BookslotPushSubscription> subscriptions) {
        Map<String, BookslotPushSubscription> unique = new LinkedHashMap<>();
        for (BookslotPushSubscription subscription : subscriptions) {
            if (subscription == null) {
                continue;
            }
            String key = StringUtils.defaultIfBlank(subscription.getUserId(), subscription.getId());
            BookslotPushSubscription current = unique.get(key);
            if (current == null || createdAt(subscription) >= createdAt(current)) {
                unique.put(key, subscription);
            }
        }
        return List.copyOf(unique.values());
    }

    private static long createdAt(BookslotPushSubscription subscription) {
        return subscription.getCreatedAt() == null ? 0L : subscription.getCreatedAt().toEpochMilli();
    }

    static String notificationTag(String calendarUrl) {
        if (StringUtils.isBlank(calendarUrl)) {
            return "bookslot-new-booking";
        }
        int eventAt = calendarUrl.indexOf("event=");
        if (eventAt < 0) {
            return "bookslot-new-booking";
        }
        String rest = calendarUrl.substring(eventAt + "event=".length());
        int amp = rest.indexOf('&');
        String event = amp < 0 ? rest : rest.substring(0, amp);
        return StringUtils.isBlank(event) ? "bookslot-new-booking" : "bookslot-" + event;
    }
}
