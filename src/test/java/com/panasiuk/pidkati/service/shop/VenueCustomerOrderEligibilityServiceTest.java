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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VenueCustomerOrderEligibilityServiceTest {

    private static final String PHONE = "+380501234567";
    private static final String LOGIN = "phone380501234567";

    @Mock private ShopOrderRepository shopOrderRepository;
    @Mock private UserRepository userRepository;

    private VenueCustomerOrderEligibilityService service;

    @BeforeEach
    void setUp() {
        CollectOnDeliveryLimitsProperties limits = new CollectOnDeliveryLimitsProperties();
        service = new VenueCustomerOrderEligibilityService(shopOrderRepository, userRepository, limits);
        // Default: no prior issues for the guest-phone path.
        lenient().when(shopOrderRepository.existsPaymentIssueCancellationForGuestPhone(eq(PHONE))).thenReturn(false);
        lenient().when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE)))
                .thenReturn(List.of());
        lenient().when(shopOrderRepository.countActiveUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE), any()))
                .thenReturn(0L);
        lenient().when(shopOrderRepository.countDeliveredPaidSinceForGuestPhone(eq(PHONE), any()))
                .thenReturn(0L);
    }

    @Test
    void eligible_whenNoPriorIssues() {
        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.isEligible()).isTrue();
        assertThat(result.getBlockReason()).isNull();
    }

    @Test
    void blocked_paymentIssueCancellation_permanent() {
        when(shopOrderRepository.existsPaymentIssueCancellationForGuestPhone(eq(PHONE))).thenReturn(true);

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.PAYMENT_ISSUE);
    }

    @Test
    void banned_whenOneDeliveredUnpaid_withinWindow() {
        ShopOrder order = new ShopOrder().setUpdatedAt(LocalDateTime.now().minusDays(5));
        when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(order));

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN);
        assertThat(result.getBanDaysLeft()).isBetween(1, 30);
    }

    @Test
    void eligible_whenBanExpired_leashCapOne() {
        ShopOrder order = new ShopOrder().setUpdatedAt(LocalDateTime.now().minusDays(40));
        when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(order));
        when(shopOrderRepository.countActiveUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE), any()))
                .thenReturn(0L);

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.isEligible()).isTrue();
    }

    @Test
    void banned_escalatesTo180DaysForSecondDeliveredUnpaid() {
        ShopOrder recent = new ShopOrder().setUpdatedAt(LocalDateTime.now().minusDays(10));
        ShopOrder older = new ShopOrder().setUpdatedAt(LocalDateTime.now().minusDays(200));
        when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(recent, older));

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN);
        assertThat(result.getBanDaysLeft()).isBetween(1, 180);
    }

    @Test
    void banned_escalatesTo365DaysForThirdDeliveredUnpaid() {
        ShopOrder recent = new ShopOrder().setUpdatedAt(LocalDateTime.now().minusDays(10));
        when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(recent, recent, recent));

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN);
        assertThat(result.getBanDaysLeft()).isBetween(1, 365);
    }

    @Test
    void outstandingBlocked_whenActiveUnpaidReachesCap() {
        when(shopOrderRepository.countActiveUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE), any()))
                .thenReturn(1L);

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.OUTSTANDING_COLLECT_ON_DELIVERY);
    }

    @Test
    void outstandingAllowed_whenReputationRaisesCap() {
        when(shopOrderRepository.countDeliveredPaidSinceForGuestPhone(eq(PHONE), any()))
                .thenReturn(5L);
        when(shopOrderRepository.countActiveUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE), any()))
                .thenReturn(1L);

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.isEligible()).isTrue();
    }

    @Test
    void reputationResetsAfterLoss_banExpired_capRebuildsFromDeliveredPaidSinceLoss() {
        // One delivered-unpaid loss 40 days ago → ban expired.
        ShopOrder loss = new ShopOrder().setUpdatedAt(LocalDateTime.now().minusDays(40));
        when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(loss));
        // Reputation counts only orders placed AFTER the loss: 5 delivered+paid (any method) since then → cap 2.
        when(shopOrderRepository.countDeliveredPaidSinceForGuestPhone(eq(PHONE), any()))
                .thenReturn(5L);
        when(shopOrderRepository.countActiveUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE), any()))
                .thenReturn(1L);

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        // cap 2 allows 1 active unpaid → eligible.
        assertThat(result.isEligible()).isTrue();
    }

    @Test
    void reputationResetsAfterLoss_banExpired_stillCappedAtOneWhenNoRecovery() {
        // One delivered-unpaid loss 40 days ago → ban expired, but no successful orders since.
        ShopOrder loss = new ShopOrder().setUpdatedAt(LocalDateTime.now().minusDays(40));
        when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(loss));
        when(shopOrderRepository.countDeliveredPaidSinceForGuestPhone(eq(PHONE), any()))
                .thenReturn(0L);
        when(shopOrderRepository.countActiveUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE), any()))
                .thenReturn(1L);

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        // cap 1, 1 active unpaid → blocked.
        assertThat(result.isEligible()).isFalse();
        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.OUTSTANDING_COLLECT_ON_DELIVERY);
    }

    @Test
    void paymentIssueCheckedByLoginWhenAccountExists() {
        when(userRepository.findById(eq(LOGIN))).thenReturn(Optional.of(new User().setLogin(LOGIN)));
        when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForCustomerLogin(eq(LOGIN)))
                .thenReturn(List.of());
        when(shopOrderRepository.countActiveUnpaidCollectOnDeliveryForCustomerLogin(eq(LOGIN), any()))
                .thenReturn(0L);
        when(shopOrderRepository.countDeliveredPaidSinceForCustomerLogin(eq(LOGIN), any()))
                .thenReturn(0L);
        when(shopOrderRepository.existsPaymentIssueCancellationForCustomerLogin(eq(LOGIN))).thenReturn(true);

        VenueCustomerOrderEligibility result = service.check(PHONE, LOGIN);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.PAYMENT_ISSUE);
    }

    @Test
    void adminOverride_bypassesBanAndCap() {
        Map<String, Object> params = new HashMap<>();
        params.put(UserVenueOrderEligibility.PARAM_VENUE_ORDER_ELIGIBILITY_OVERRIDE, true);
        User user = new User().setLogin(LOGIN).setParameters(params);
        when(userRepository.findById(eq(LOGIN))).thenReturn(Optional.of(user));
        // Even with a delivered-unpaid order, override wins (stub lenient: override short-circuits before the query).
        lenient().when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForCustomerLogin(eq(LOGIN)))
                .thenReturn(List.of(new ShopOrder().setUpdatedAt(LocalDateTime.now().minusDays(1))));

        VenueCustomerOrderEligibility result = service.check(PHONE, LOGIN);

        assertThat(result.isEligible()).isTrue();
        assertThat(result.getBlockReason()).isNull();
    }

    @Test
    void banned_whenCustomerFaultCancellationOutForDelivery() {
        ShopOrder cancelled = new ShopOrder()
                .setFulfillmentStatus(ShopFulfillmentStatus.CANCELLED)
                .setFulfillmentStatusBeforeCancellation(ShopFulfillmentStatus.OUT_FOR_DELIVERY)
                .setCancelledAt(LocalDateTime.now().minusDays(3));
        when(shopOrderRepository.findCustomerFaultLossCancellationsForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(cancelled));

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN);
        assertThat(result.getBanDaysLeft()).isBetween(1, 30);
    }

    @Test
    void banned_whenCustomerFaultCancellationPreparingWithPackedLine() {
        ShopOrderLineItem packed = new ShopOrderLineItem().setPackedByVenue(true);
        ShopOrder cancelled = new ShopOrder()
                .setFulfillmentStatus(ShopFulfillmentStatus.CANCELLED)
                .setFulfillmentStatusBeforeCancellation(ShopFulfillmentStatus.PREPARING)
                .setCancelledAt(LocalDateTime.now().minusDays(2))
                .setItems(List.of(packed));
        when(shopOrderRepository.findCustomerFaultLossCancellationsForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(cancelled));

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN);
    }

    @Test
    void banned_whenCustomerFaultCancellationReadyForPickup() {
        ShopOrder cancelled = new ShopOrder()
                .setFulfillmentStatus(ShopFulfillmentStatus.CANCELLED)
                .setFulfillmentStatusBeforeCancellation(ShopFulfillmentStatus.READY_FOR_PICKUP)
                .setCancelledAt(LocalDateTime.now().minusDays(1));
        when(shopOrderRepository.findCustomerFaultLossCancellationsForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(cancelled));

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN);
    }

    @Test
    void customerFaultCancellationPreparingNoPacked_isNotALoss() {
        ShopOrder cancelled = new ShopOrder()
                .setFulfillmentStatus(ShopFulfillmentStatus.CANCELLED)
                .setFulfillmentStatusBeforeCancellation(ShopFulfillmentStatus.PREPARING)
                .setCancelledAt(LocalDateTime.now().minusDays(2));
        when(shopOrderRepository.findCustomerFaultLossCancellationsForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(cancelled));

        VenueCustomerOrderEligibility result = service.check(PHONE, null);

        assertThat(result.isEligible()).isTrue();
    }

    @Test
    void assertEligible_throwsWhenBanned() {
        ShopOrder order = new ShopOrder().setUpdatedAt(LocalDateTime.now().minusDays(5));
        when(shopOrderRepository.findDeliveredUnpaidCollectOnDeliveryForGuestPhone(eq(PHONE)))
                .thenReturn(List.of(order));

        assertThatThrownBy(() -> service.assertEligible(PHONE, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unpaid delivery ban");
    }

    @Test
    void blankPhone_isAlwaysEligible() {
        VenueCustomerOrderEligibility result = service.check("", null);

        assertThat(result.isEligible()).isTrue();
    }
}
