package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.shop.CollectOnDeliveryLimitsProperties;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderLineItem;
import com.panasiuk.pidkati.model.shop.VenueCustomerOrderBlockReason;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.users.UserVenueOrderEligibility;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VenueCustomerOrderEligibilityService {

    private final ShopOrderRepository shopOrderRepository;
    private final UserRepository userRepository;
    private final CollectOnDeliveryLimitsProperties limitsProperties;

    public VenueCustomerOrderEligibility check(String normalizedPhone, String customerUserLogin) {
        if (StringUtils.isBlank(normalizedPhone)) {
            return VenueCustomerOrderEligibility.eligible();
        }
        if (StringUtils.isNotBlank(customerUserLogin)) {
            User user = userRepository.findById(customerUserLogin).orElse(null);
            if (user != null && UserVenueOrderEligibility.hasOverride(user)) {
                return VenueCustomerOrderEligibility.eligible();
            }
        }

        boolean hasLogin = StringUtils.isNotBlank(customerUserLogin);

        // --- Losses that feed the abuse ban: delivered-unpaid + customer-fault cancellations ---
        List<ShopOrder> deliveredUnpaid = hasLogin
                ? shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForCustomerLogin(customerUserLogin)
                : shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForGuestPhone(normalizedPhone);
        List<ShopOrder> customerFaultCancellations = hasLogin
                ? shopOrderRepository.findCustomerFaultLossCancellationsForCustomerLogin(customerUserLogin)
                : shopOrderRepository.findCustomerFaultLossCancellationsForGuestPhone(normalizedPhone);
        List<ShopOrder> losses = new java.util.ArrayList<>(deliveredUnpaid);
        losses.addAll(filterCustomerFaultLosses(customerFaultCancellations));
        int lossCount = losses.size();

        // --- Unpaid-delivery ban (escalating card-only window) ---
        if (lossCount > 0) {
            int banDaysLeft = currentBanDaysLeft(losses);
            if (banDaysLeft > 0) {
                return VenueCustomerOrderEligibility.banned(banDaysLeft);
            }
        }

        // --- Outstanding collect-on-delivery cap (reputation-scaled; resets after a loss) ---
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime activeCutoff = now.minusHours(limitsProperties.getOutstandingWindowHours());
        long activeUnpaid = hasLogin
                ? shopOrderRepository.countActiveUnpaidCollectOnDeliveryForCustomerLogin(customerUserLogin, activeCutoff)
                : shopOrderRepository.countActiveUnpaidCollectOnDeliveryForGuestPhone(normalizedPhone, activeCutoff);
        // Reputation = delivered+paid orders (any payment method) placed AFTER the most recent loss;
        // if there are no losses, the whole delivered+paid history counts (progress is never reset).
        // Use the epoch (1970-01-01) as the "no cutoff" sentinel — LocalDateTime.MIN overflows when
        // Spring Data converts it to a java.util.Date for MongoDB.
        LocalDateTime reputationCutoff = lossCount > 0 ? latestLossTimestamp(losses) : LocalDateTime.of(1970, 1, 1, 0, 0);
        long reputation = hasLogin
                ? shopOrderRepository.countDeliveredPaidSinceForCustomerLogin(customerUserLogin, reputationCutoff)
                : shopOrderRepository.countDeliveredPaidSinceForGuestPhone(normalizedPhone, reputationCutoff);
        int cap = capForReputation(reputation);
        if (activeUnpaid >= cap) {
            return VenueCustomerOrderEligibility.blocked(VenueCustomerOrderBlockReason.OUTSTANDING_COLLECT_ON_DELIVERY);
        }

        // --- Legacy payment-issue cancellation block ---
        if (hasPaymentIssueCancellation(normalizedPhone, customerUserLogin)) {
            return VenueCustomerOrderEligibility.blocked(VenueCustomerOrderBlockReason.PAYMENT_ISSUE);
        }
        return VenueCustomerOrderEligibility.eligible();
    }

    public void assertEligible(String normalizedPhone, String customerUserLogin) {
        VenueCustomerOrderEligibility eligibility = check(normalizedPhone, customerUserLogin);
        if (!eligibility.isEligible()) {
            throw new IllegalArgumentException(blockMessage(eligibility.getBlockReason(), eligibility.getBanDaysLeft()));
        }
    }

    private int currentBanDaysLeft(List<ShopOrder> losses) {
        LocalDateTime latest = losses.stream()
                .map(this::lossTimestamp)
                .filter(java.util.Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(null);
        if (latest == null) {
            return 0;
        }
        int durationDays = banDurationDays(losses.size());
        LocalDateTime banUntil = latest.plusDays(durationDays);
        LocalDateTime now = LocalDateTime.now();
        if (!now.isBefore(banUntil)) {
            return 0;
        }
        return (int) Math.max(1L, ChronoUnit.DAYS.between(now.toLocalDate(), banUntil.toLocalDate()));
    }

    /**
     * The moment a loss "happened": for a delivered-unpaid order it's when it was marked delivered
     * ({@code updatedAt}); for a customer-fault cancellation it's the cancellation time.
     */
    private LocalDateTime lossTimestamp(ShopOrder order) {
        if (order.getFulfillmentStatus() == ShopFulfillmentStatus.CANCELLED) {
            return order.getCancelledAt() != null ? order.getCancelledAt() : order.getUpdatedAt();
        }
        return order.getUpdatedAt();
    }

    /**
     * Applies the loss rule to customer-fault cancellations: only count cancellations where the
     * order had already reached out-for-delivery, ready-for-pickup, or was preparing with at
     * least one packed line (i.e. real fulfilment effort was already spent before the customer
     * caused the cancellation).
     */
    private List<ShopOrder> filterCustomerFaultLosses(List<ShopOrder> cancellations) {
        List<ShopOrder> losses = new java.util.ArrayList<>();
        for (ShopOrder order : cancellations) {
            ShopFulfillmentStatus before = order.getFulfillmentStatusBeforeCancellation();
            if (before == ShopFulfillmentStatus.OUT_FOR_DELIVERY
                    || before == ShopFulfillmentStatus.READY_FOR_PICKUP) {
                losses.add(order);
            } else if (before == ShopFulfillmentStatus.PREPARING && hasAnyPackedLine(order)) {
                losses.add(order);
            }
        }
        return losses;
    }

    private static boolean hasAnyPackedLine(ShopOrder order) {
        if (order.getItems() == null) {
            return false;
        }
        return order.getItems().stream().anyMatch(ShopOrderLineItem::isPackedByVenue);
    }

    private int banDurationDays(int deliveredUnpaidCount) {
        List<Integer> durations = limitsProperties.getBanDurationsDays();
        if (durations == null || durations.isEmpty()) {
            return 30;
        }
        // count is 1-based; last entry covers 3+.
        int index = Math.min(deliveredUnpaidCount - 1, durations.size() - 1);
        index = Math.max(index, 0);
        return durations.get(index);
    }

    private int capForReputation(long deliveredPaidCount) {
        List<Integer> tiers = limitsProperties.getCapTierThresholdsPaid();
        int tier1 = tiers.size() > 0 ? tiers.get(0) : 3;
        int tier2 = tiers.size() > 1 ? tiers.get(1) : 11;
        if (deliveredPaidCount < tier1) {
            return 1;
        }
        if (deliveredPaidCount < tier2) {
            return 2;
        }
        return 3;
    }

    private LocalDateTime latestLossTimestamp(List<ShopOrder> losses) {
        return losses.stream()
                .map(this::lossTimestamp)
                .filter(java.util.Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(LocalDateTime.of(1970, 1, 1, 0, 0));
    }

    private boolean hasPaymentIssueCancellation(String normalizedPhone, String customerUserLogin) {
        if (StringUtils.isNotBlank(customerUserLogin)
                && shopOrderRepository.existsPaymentIssueCancellationForCustomerLogin(customerUserLogin)) {
            return true;
        }
        return shopOrderRepository.existsPaymentIssueCancellationForGuestPhone(normalizedPhone);
    }

    private static String blockMessage(VenueCustomerOrderBlockReason reason, Integer banDaysLeft) {
        if (reason == VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN) {
            return "Customer is blocked: unpaid delivery ban, " + (banDaysLeft != null ? banDaysLeft : 0) + " days left";
        }
        if (reason == VenueCustomerOrderBlockReason.OUTSTANDING_COLLECT_ON_DELIVERY) {
            return "Customer is blocked: too many active unpaid collect-on-delivery orders";
        }
        if (reason == VenueCustomerOrderBlockReason.DELIVERED_UNPAID) {
            return "Customer is blocked: prior order was delivered without payment";
        }
        return "Customer is blocked: prior order had a payment issue";
    }
}
