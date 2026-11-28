package com.panasiuk.pidkati.service.bookslot.billing;

import com.panasiuk.pidkati.config.bookslot.BookslotBillingProperties;
import com.panasiuk.pidkati.dto.bookslot.BookslotBillingDto;
import com.panasiuk.pidkati.model.bookslot.BookslotSubscription;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotSubscriptionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.BookslotCurrency;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@Service
public class BookslotBillingService {

    private static final String COMPED_WORKSPACE_ID = "ws_oksananails";
    private static final String COMPED_HOST_VELVET = "velvetnails";
    private static final String COMPED_HOST_OKSANA = "oksananails";

    private final BookslotSubscriptionRepository subscriptionRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotBillingProperties properties;
    private final Clock clock;

    @Autowired
    public BookslotBillingService(
            BookslotSubscriptionRepository subscriptionRepository,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotBillingProperties properties) {
        this(subscriptionRepository, workspaceRepository, properties, Clock.systemUTC());
    }

    public BookslotBillingService(
            BookslotSubscriptionRepository subscriptionRepository,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotBillingProperties properties,
            Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.workspaceRepository = workspaceRepository;
        this.properties = properties;
        this.clock = clock;
    }

    public BookslotBillingDto getOrCreateForWorkspace(String workspaceId) {
        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
        BookslotSubscription subscription = subscriptionRepository.findByWorkspaceId(workspaceId).orElse(null);
        if (subscription == null) {
            if (!workspace.isPublished()) {
                return toDto(workspace, null);
            }
            subscription = insertForPublished(workspace);
        }
        return toDto(workspace, subscription);
    }

    public void startTrialIfAbsent(BookslotWorkspace workspace) {
        if (workspace == null || workspace.getId() == null || workspace.getId().isBlank()) {
            return;
        }
        if (!workspace.isPublished()) {
            return;
        }
        if (subscriptionRepository.findByWorkspaceId(workspace.getId()).isPresent()) {
            return;
        }
        insertForPublished(workspace);
    }

    public boolean bookingsEnabled(String workspaceId) {
        return getOrCreateForWorkspace(workspaceId).isBookingsEnabled();
    }

    public boolean isCompedWorkspace(String id, String hostLabel) {
        if (COMPED_WORKSPACE_ID.equals(id)) {
            return true;
        }
        return COMPED_HOST_VELVET.equals(hostLabel) || COMPED_HOST_OKSANA.equals(hostLabel);
    }

    private BookslotSubscription insertForPublished(BookslotWorkspace workspace) {
        Instant now = Instant.now(clock);
        BookslotSubscription subscription = new BookslotSubscription().setWorkspaceId(workspace.getId());
        if (isCompedWorkspace(workspace.getId(), workspace.getHostLabel())) {
            subscription.setStatus(BookslotBillingStatus.COMPED);
        } else {
            subscription.setStatus(BookslotBillingStatus.TRIAL)
                    .setTrialEndsAt(now.plus(Duration.ofDays(BookslotBillingAccess.TRIAL_DAYS)));
        }
        return subscriptionRepository.save(subscription);
    }

    private BookslotBillingDto toDto(BookslotWorkspace workspace, BookslotSubscription subscription) {
        BookslotBillingStatus stored = subscription == null || subscription.getStatus() == null
                ? BookslotBillingStatus.NONE
                : subscription.getStatus();
        Instant trialEndsAt = subscription == null ? null : subscription.getTrialEndsAt();
        Instant pastDueSince = subscription == null ? null : subscription.getPastDueSince();
        Instant now = Instant.now(clock);
        String currency = BookslotCurrency.sanitizeOrDefault(workspace.getDefaultCurrency());
        String priceId = priceIdFor(currency);
        boolean checkoutConfigured = priceId != null && !priceId.isBlank();
        return new BookslotBillingDto()
                .setWorkspaceId(workspace.getId())
                .setStatus(BookslotBillingAccess.effectiveStatus(stored, trialEndsAt, pastDueSince, now))
                .setStoredStatus(stored)
                .setBookingsEnabled(BookslotBillingAccess.bookingsEnabled(stored, trialEndsAt, pastDueSince, now))
                .setTrialEndsAt(trialEndsAt)
                .setCurrentPeriodEnd(subscription == null ? null : subscription.getCurrentPeriodEnd())
                .setCancelAtPeriodEnd(subscription != null && subscription.isCancelAtPeriodEnd())
                .setCheckoutConfigured(checkoutConfigured)
                .setPriceLabel(checkoutConfigured ? currency + " monthly" : null);
    }

    private String priceIdFor(String currency) {
        Map<String, String> priceIds = properties.getPriceIds();
        if (priceIds == null) {
            return null;
        }
        return priceIds.get(currency);
    }
}
