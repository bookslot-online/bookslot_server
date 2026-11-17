package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.ShopAnalyticsStaffMetricDTO;
import com.panasiuk.pidkati.dto.shop.ShopAnalyticsSummaryDTO;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderTotals;
import com.panasiuk.pidkati.model.shop.ShopOrderWorkflowEvent;
import com.panasiuk.pidkati.model.shop.ShopOrderWorkflowEventType;
import com.panasiuk.pidkati.model.shop.ShopVenueShift;
import com.panasiuk.pidkati.model.shop.ShopVenueShiftMember;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.shop.ShopOrderWorkflowEventRepository;
import com.panasiuk.pidkati.repository.shop.ShopVenueShiftRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShopAnalyticsServiceTest {

    private static final LocalDateTime DAY_START = LocalDateTime.of(2026, 8, 2, 0, 0, 0);
    private static final LocalDateTime DAY_END = LocalDateTime.of(2026, 8, 2, 23, 59, 59, 999_999_999);
    private static final LocalDateTime PREP = LocalDateTime.of(2026, 8, 2, 19, 27, 13);
    private static final LocalDateTime READY = LocalDateTime.of(2026, 8, 2, 19, 28, 14);
    private static final LocalDateTime JOINED = LocalDateTime.of(2026, 8, 2, 19, 27, 56);

    @Mock private ShopOrderRepository shopOrderRepository;
    @Mock private ShopOrderWorkflowEventRepository workflowEventRepository;
    @Mock private ShopVenueShiftRepository shopVenueShiftRepository;
    @Mock private UserRepository userRepository;

    private ShopAnalyticsService service;

    @BeforeEach
    void setUp() {
        service = new ShopAnalyticsService(
                shopOrderRepository, workflowEventRepository, shopVenueShiftRepository, userRepository);
    }

    @Test
    void kitchenFilter_revenueByDayMatchesReadyDayNotDeliveryDay() {
        User yulia = new User().setLogin("cook_yulia").setRoles(List.of("KITCHEN"));
        when(userRepository.findById("cook_yulia")).thenReturn(Optional.of(yulia));

        LocalDateTime joined = PREP.minusMinutes(5);
        when(shopVenueShiftRepository.findByMembersLogin("cook_yulia"))
                .thenReturn(List.of(activeKitchenShift("cook_yulia", joined)));

        // Ready on Aug 2, delivered next day — both kitchen charts must use Aug 2.
        ShopOrder order = deliveredOrder("o-ready-day", PREP, READY, 42000)
                .setEnteredDeliveredAt(READY.plusDays(1));
        when(shopOrderRepository.findWithKitchenStagesInPeriod(DAY_START, DAY_END)).thenReturn(List.of(order));
        when(shopOrderRepository.findCancelledInPeriod(DAY_START, DAY_END)).thenReturn(List.of());

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, "cook_yulia");

        assertThat(dto.getOrdersMarkedReadyCount()).isEqualTo(1);
        assertThat(dto.getDeliveredOrdersCount()).isEqualTo(1);
        assertThat(dto.getTotalRevenueCents()).isEqualTo(42000);
        assertThat(dto.getRevenueByDay()).hasSize(1);
        assertThat(dto.getRevenueByDay().getFirst().getDay()).isEqualTo(READY.toLocalDate());
        assertThat(dto.getRevenueByDay().getFirst().getOrdersCount()).isEqualTo(1);
        assertThat(dto.getRevenueByDay().getFirst().getRevenueCents()).isEqualTo(42000);
        assertThat(dto.getPrepTimeByDay()).hasSize(1);
        assertThat(dto.getPrepTimeByDay().getFirst().getDay()).isEqualTo(READY.toLocalDate());
        assertThat(dto.getPrepTimeByDay().getFirst().getOrdersCount()).isEqualTo(1);
    }

    @Test
    void kitchenFilter_prepChartOrdersCountMatchesMarkedReadyEvenWithoutPrepStamp() {
        User yulia = new User().setLogin("cook_yulia").setRoles(List.of("KITCHEN"));
        when(userRepository.findById("cook_yulia")).thenReturn(Optional.of(yulia));

        LocalDateTime joined = PREP.minusMinutes(5);
        when(shopVenueShiftRepository.findByMembersLogin("cook_yulia"))
                .thenReturn(List.of(activeKitchenShift("cook_yulia", joined)));

        ShopOrder withPrep = deliveredOrder("o-with", PREP, READY, 12000);
        ShopOrder readyOnly = deliveredOrder("o-ready-only", PREP, READY.plusMinutes(1), 8000)
                .setEnteredPreparingAt(null);
        when(shopOrderRepository.findWithKitchenStagesInPeriod(DAY_START, DAY_END))
                .thenReturn(List.of(withPrep, readyOnly));
        when(shopOrderRepository.findCancelledInPeriod(DAY_START, DAY_END)).thenReturn(List.of());

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, "cook_yulia");

        assertThat(dto.getOrdersMarkedReadyCount()).isEqualTo(2);
        assertThat(dto.getPrepTimeByDay()).hasSize(1);
        assertThat(dto.getPrepTimeByDay().getFirst().getOrdersCount()).isEqualTo(2);
        assertThat(dto.getPrepTimeByDay().getFirst().getAvgSeconds()).isEqualTo(61.0);
        assertThat(dto.getSamplesPreparingToReady()).isEqualTo(1);
    }

    @Test
    void kitchenFilter_readyOnlyStillGetsAvgPrepFromBothTimestamps() {
        User yulia = new User().setLogin("cook_yulia").setRoles(List.of("KITCHEN"));
        when(userRepository.findById("cook_yulia")).thenReturn(Optional.of(yulia));

        ShopVenueShift shift = activeKitchenShift("cook_yulia", JOINED);
        when(shopVenueShiftRepository.findByMembersLogin("cook_yulia")).thenReturn(List.of(shift));

        ShopOrder order = deliveredOrder("o-1", PREP, READY, 50000);
        when(shopOrderRepository.findWithKitchenStagesInPeriod(DAY_START, DAY_END)).thenReturn(List.of(order));
        when(shopOrderRepository.findCancelledInPeriod(DAY_START, DAY_END)).thenReturn(List.of());

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, "cook_yulia");

        assertThat(dto.getOrdersAcceptedCount()).isZero();
        assertThat(dto.getOrdersMarkedReadyCount()).isEqualTo(1);
        assertThat(dto.getAvgSecondsPreparingToReady()).isEqualTo(61.0);
        assertThat(dto.getSamplesPreparingToReady()).isEqualTo(1);
        assertThat(dto.getPrepTimeByDay()).hasSize(1);
        assertThat(dto.getPrepTimeByDay().getFirst().getOrdersCount()).isEqualTo(1);
        assertThat(dto.getDeliveredOrdersCount()).isEqualTo(1);
        assertThat(dto.getTotalRevenueCents()).isEqualTo(50000);
    }

    @Test
    void kitchenFilter_fullCycleInTenure_countsAcceptedReadyAndAvgPrep() {
        User yulia = new User().setLogin("cook_yulia").setRoles(List.of("KITCHEN"));
        when(userRepository.findById("cook_yulia")).thenReturn(Optional.of(yulia));

        LocalDateTime joined = PREP.minusMinutes(5);
        when(shopVenueShiftRepository.findByMembersLogin("cook_yulia"))
                .thenReturn(List.of(activeKitchenShift("cook_yulia", joined)));

        ShopOrder order = deliveredOrder("o-2", PREP, READY, 12000);
        when(shopOrderRepository.findWithKitchenStagesInPeriod(DAY_START, DAY_END)).thenReturn(List.of(order));
        when(shopOrderRepository.findCancelledInPeriod(DAY_START, DAY_END)).thenReturn(List.of());

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, "cook_yulia");

        assertThat(dto.getOrdersAcceptedCount()).isEqualTo(1);
        assertThat(dto.getOrdersMarkedReadyCount()).isEqualTo(1);
        assertThat(dto.getAvgSecondsPreparingToReady()).isEqualTo(61.0);
        assertThat(dto.getSamplesPreparingToReady()).isEqualTo(1);
        assertThat(dto.getPrepTimeByDay()).hasSize(1);
        assertThat(dto.getPrepTimeByDay().getFirst().getAvgSeconds()).isEqualTo(61.0);
        assertThat(dto.getPrepTimeByDay().getFirst().getOrdersCount()).isEqualTo(1);
    }

    @Test
    void globalLeaderboard_creditsKitchenViaTenureNotActor() {
        User yulia = new User().setLogin("cook_yulia").setFirstName("Yulia").setLastName("K")
                .setRoles(List.of("KITCHEN"));
        User cashier = new User().setLogin("denysPanasiuk").setFirstName("Denys").setLastName("P")
                .setRoles(List.of("VENUE"));
        when(userRepository.findById("cook_yulia")).thenReturn(Optional.of(yulia));
        when(userRepository.findById("denysPanasiuk")).thenReturn(Optional.of(cashier));

        ShopOrder order = deliveredOrder("o-1", PREP, READY, 50000);
        when(shopOrderRepository.findDeliveredCompletedInPeriod(DAY_START, DAY_END)).thenReturn(List.of(order));
        when(shopOrderRepository.findCancelledInPeriod(DAY_START, DAY_END)).thenReturn(List.of());
        when(shopOrderRepository.findWithKitchenStagesInPeriod(DAY_START, DAY_END)).thenReturn(List.of(order));
        when(shopVenueShiftRepository.findOverlappingPeriod(DAY_START, DAY_END))
                .thenReturn(List.of(activeKitchenShift("cook_yulia", JOINED)));

        ShopOrderWorkflowEvent prepEvent = fulfillmentEvent("o-1", "denysPanasiuk", ShopFulfillmentStatus.PREPARING, PREP);
        ShopOrderWorkflowEvent readyEvent = fulfillmentEvent("o-1", "denysPanasiuk", ShopFulfillmentStatus.READY_FOR_PICKUP, READY);
        when(workflowEventRepository.findByOrderIdIn(List.of("o-1"))).thenReturn(List.of(prepEvent, readyEvent));
        when(workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                eq(ShopOrderWorkflowEventType.ORDER_CANCELLED), any(), any())).thenReturn(List.of());

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, null);

        ShopAnalyticsStaffMetricDTO cookRow = dto.getStaffLeaderboard().stream()
                .filter(r -> "cook_yulia".equals(r.getLogin()))
                .findFirst()
                .orElseThrow();
        ShopAnalyticsStaffMetricDTO cashierRow = dto.getStaffLeaderboard().stream()
                .filter(r -> "denysPanasiuk".equals(r.getLogin()))
                .findFirst()
                .orElseThrow();

        assertThat(cookRow.getOrdersAcceptedCount()).isZero();
        assertThat(cookRow.getOrdersMarkedReadyCount()).isEqualTo(1);
        assertThat(cookRow.getAvgSecondsPreparingToReady()).isEqualTo(61.0);

        assertThat(cashierRow.getOrdersAcceptedCount()).isEqualTo(1);
        assertThat(cashierRow.getOrdersMarkedReadyCount()).isEqualTo(1);
    }

    @Test
    void resolveOperationalRole_priority() {
        assertThat(ShopAnalyticsService.resolveOperationalRole(List.of("KITCHEN")))
                .isEqualTo(ShopAnalyticsService.OperationalRole.KITCHEN);
        assertThat(ShopAnalyticsService.resolveOperationalRole(List.of("VENUE", "ADMIN")))
                .isEqualTo(ShopAnalyticsService.OperationalRole.VENUE);
        assertThat(ShopAnalyticsService.resolveOperationalRole(List.of("COURIER")))
                .isEqualTo(ShopAnalyticsService.OperationalRole.COURIER);
    }

    @Test
    void venueFilter_includesRevenueAndAcceptanceTimeByDay() {
        User cashier = new User().setLogin("denysPanasiuk").setRoles(List.of("VENUE"));
        when(userRepository.findById("denysPanasiuk")).thenReturn(Optional.of(cashier));

        LocalDateTime created = PREP.minusMinutes(2);
        ShopOrder order = deliveredOrder("o-v1", PREP, READY, 80000).setCreatedAt(created);
        when(shopOrderRepository.findDeliveredCompletedInPeriod(DAY_START, DAY_END)).thenReturn(List.of(order));
        when(workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                eq(ShopOrderWorkflowEventType.ORDER_CANCELLED), any(), any())).thenReturn(List.of());

        ShopOrderWorkflowEvent prepEvent = fulfillmentEvent("o-v1", "denysPanasiuk", ShopFulfillmentStatus.PREPARING, PREP);
        when(workflowEventRepository.findByOrderIdIn(List.of("o-v1"))).thenReturn(List.of(prepEvent));

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, "denysPanasiuk");

        assertThat(dto.getRevenueByDay()).hasSize(1);
        assertThat(dto.getRevenueByDay().getFirst().getRevenueCents()).isEqualTo(80000);
        assertThat(dto.getRevenueByDay().getFirst().getOrdersCount()).isEqualTo(1);
        assertThat(dto.getAcceptanceTimeByDay()).hasSize(1);
        assertThat(dto.getAcceptanceTimeByDay().getFirst().getAvgSeconds()).isEqualTo(120.0);
        assertThat(dto.getAcceptanceTimeByDay().getFirst().getOrdersCount()).isEqualTo(1);
    }

    @Test
    void courierFilter_creditsDeliveryByAssignmentEvenIfSomeoneElseClickedDelivered() {
        User courier = new User().setLogin("den4ik").setRoles(List.of("COURIER"));
        when(userRepository.findById("den4ik")).thenReturn(Optional.of(courier));

        LocalDateTime out = READY.plusMinutes(5);
        LocalDateTime del = out.plusMinutes(4).plusSeconds(3);
        ShopOrder order = deliveredOrder("o-c1", PREP, READY, 104900)
                .setAssignedCourierLogin("den4ik")
                .setEnteredOutForDeliveryAt(out)
                .setEnteredDeliveredAt(del);
        when(shopOrderRepository.findDeliveredCompletedInPeriod(DAY_START, DAY_END)).thenReturn(List.of(order));
        when(workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                eq(ShopOrderWorkflowEventType.ORDER_CANCELLED), any(), any())).thenReturn(List.of());

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, "den4ik");

        assertThat(dto.getOrdersAssignedCount()).isEqualTo(1);
        assertThat(dto.getOrdersDeliveredByCourierCount()).isEqualTo(1);
        assertThat(dto.getDeliveredRevenueCents()).isEqualTo(104900);
        assertThat(dto.getDeliveredOrdersCount()).isEqualTo(1);
        assertThat(dto.getAvgSecondsOutToDelivered()).isEqualTo(243.0);
        assertThat(dto.getRevenueByDay()).hasSize(1);
        assertThat(dto.getRevenueByDay().getFirst().getRevenueCents()).isEqualTo(104900);
        assertThat(dto.getRevenueByDay().getFirst().getOrdersCount()).isEqualTo(1);
        assertThat(dto.getRevenueByDay().getFirst().getDay()).isEqualTo(del.toLocalDate());
        assertThat(dto.getDeliveryTimeByDay()).hasSize(1);
        assertThat(dto.getDeliveryTimeByDay().getFirst().getAvgSeconds()).isEqualTo(243.0);
        assertThat(dto.getDeliveryTimeByDay().getFirst().getOrdersCount()).isEqualTo(1);
        assertThat(dto.getDeliveryTimeByDay().getFirst().getDay()).isEqualTo(del.toLocalDate());
    }

    @Test
    void courierFilter_dayChartsAlignEvenWithoutOutTimestamp() {
        User courier = new User().setLogin("den4ik").setRoles(List.of("COURIER"));
        when(userRepository.findById("den4ik")).thenReturn(Optional.of(courier));

        LocalDateTime del = READY.plusMinutes(10);
        ShopOrder withOut = deliveredOrder("o-c-out", PREP, READY, 50000)
                .setAssignedCourierLogin("den4ik")
                .setEnteredOutForDeliveryAt(READY.plusMinutes(5))
                .setEnteredDeliveredAt(del);
        ShopOrder missingOut = deliveredOrder("o-c-no-out", PREP, READY, 30000)
                .setAssignedCourierLogin("den4ik")
                .setEnteredOutForDeliveryAt(null)
                .setEnteredDeliveredAt(del.plusSeconds(30));
        when(shopOrderRepository.findDeliveredCompletedInPeriod(DAY_START, DAY_END))
                .thenReturn(List.of(withOut, missingOut));
        when(workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                eq(ShopOrderWorkflowEventType.ORDER_CANCELLED), any(), any())).thenReturn(List.of());

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, "den4ik");

        assertThat(dto.getDeliveredOrdersCount()).isEqualTo(2);
        assertThat(dto.getTotalRevenueCents()).isEqualTo(80000);
        assertThat(dto.getRevenueByDay()).hasSize(1);
        assertThat(dto.getRevenueByDay().getFirst().getOrdersCount()).isEqualTo(2);
        assertThat(dto.getDeliveryTimeByDay()).hasSize(1);
        assertThat(dto.getDeliveryTimeByDay().getFirst().getOrdersCount()).isEqualTo(2);
        assertThat(dto.getDeliveryTimeByDay().getFirst().getAvgSeconds()).isEqualTo(300.0);
        assertThat(dto.getSamplesOutToDelivered()).isEqualTo(1);
    }

    @Test
    void globalSummary_splitsCreatedOrdersByWebsiteAndVenueQuick() {
        when(shopOrderRepository.findDeliveredCompletedInPeriod(DAY_START, DAY_END)).thenReturn(List.of());
        when(shopOrderRepository.findCancelledInPeriod(DAY_START, DAY_END)).thenReturn(List.of());
        when(workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                eq(ShopOrderWorkflowEventType.ORDER_CANCELLED), any(), any())).thenReturn(List.of());

        ShopOrder website = new ShopOrder()
                .setId("web-1")
                .setCreatedAt(PREP)
                .setFulfillmentStatus(ShopFulfillmentStatus.DELIVERED)
                .setTotals(new ShopOrderTotals().setTotalCents(10000));
        ShopOrder venue = new ShopOrder()
                .setId("venue-1")
                .setCreatedAt(PREP.plusHours(1))
                .setFulfillmentStatus(ShopFulfillmentStatus.CANCELLED)
                .setParameters(java.util.Map.of(
                        "phoneConfirmedByStaff", true,
                        "venueQuickOrder", true))
                .setTotals(new ShopOrderTotals().setTotalCents(5000));
        when(shopOrderRepository.findCreatedInPeriod(DAY_START, DAY_END)).thenReturn(List.of(website, venue));

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, null);

        assertThat(dto.getWebsiteOrders().getOrdersCreatedCount()).isEqualTo(1);
        assertThat(dto.getWebsiteOrders().getTotalRevenueCents()).isEqualTo(10000);
        assertThat(dto.getWebsiteOrders().getDeliveredCount()).isEqualTo(1);
        assertThat(dto.getVenueQuickOrders().getOrdersCreatedCount()).isEqualTo(1);
        assertThat(dto.getVenueQuickOrders().getCancelledCount()).isEqualTo(1);
        assertThat(dto.getVenueQuickOrders().getTotalRevenueCents()).isEqualTo(5000);
    }

    @Test
    void globalSummary_websiteOrderWithPhoneConfirmedByStaff_countsAsWebsite() {
        when(shopOrderRepository.findDeliveredCompletedInPeriod(DAY_START, DAY_END)).thenReturn(List.of());
        when(shopOrderRepository.findCancelledInPeriod(DAY_START, DAY_END)).thenReturn(List.of());
        when(workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                eq(ShopOrderWorkflowEventType.ORDER_CANCELLED), any(), any())).thenReturn(List.of());

        ShopOrder websitePhoneConfirmed = new ShopOrder()
                .setId("web-phone-confirmed")
                .setCustomerUserLogin("denysPanasiuk")
                .setCreatedAt(PREP)
                .setFulfillmentStatus(ShopFulfillmentStatus.NEW)
                .setParameters(java.util.Map.of("phoneConfirmedByStaff", true))
                .setTotals(new ShopOrderTotals().setTotalCents(12000));
        when(shopOrderRepository.findCreatedInPeriod(DAY_START, DAY_END)).thenReturn(List.of(websitePhoneConfirmed));

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, null);

        assertThat(dto.getWebsiteOrders().getOrdersCreatedCount()).isEqualTo(1);
        assertThat(dto.getWebsiteOrders().getTotalRevenueCents()).isEqualTo(12000);
        assertThat(dto.getVenueQuickOrders().getOrdersCreatedCount()).isEqualTo(0);
    }

    @Test
    void globalSummary_legacyPhoneOnlyVenueOrder_countsAsVenueQuick() {
        when(shopOrderRepository.findDeliveredCompletedInPeriod(DAY_START, DAY_END)).thenReturn(List.of());
        when(shopOrderRepository.findCancelledInPeriod(DAY_START, DAY_END)).thenReturn(List.of());
        when(workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                eq(ShopOrderWorkflowEventType.ORDER_CANCELLED), any(), any())).thenReturn(List.of());

        ShopOrder legacyVenue = new ShopOrder()
                .setId("venue-legacy-phone")
                .setCustomerUserLogin("phone420720510590")
                .setCreatedAt(PREP)
                .setFulfillmentStatus(ShopFulfillmentStatus.NEW)
                .setParameters(java.util.Map.of("phoneConfirmedByStaff", true))
                .setTotals(new ShopOrderTotals().setTotalCents(8000));
        when(shopOrderRepository.findCreatedInPeriod(DAY_START, DAY_END)).thenReturn(List.of(legacyVenue));

        ShopAnalyticsSummaryDTO dto = service.summary(DAY_START, DAY_END, null);

        assertThat(dto.getVenueQuickOrders().getOrdersCreatedCount()).isEqualTo(1);
        assertThat(dto.getWebsiteOrders().getOrdersCreatedCount()).isEqualTo(0);
    }

    private static ShopVenueShift activeKitchenShift(String login, LocalDateTime addedAt) {
        ShopVenueShift shift = new ShopVenueShift()
                .setCityId("cz_praha")
                .setStartedAt(DAY_START.plusHours(10));
        shift.getMembers().add(new ShopVenueShiftMember()
                .setLogin(login)
                .setRole("KITCHEN")
                .setAddedAt(addedAt));
        return shift;
    }

    private static ShopOrder deliveredOrder(String id, LocalDateTime prep, LocalDateTime ready, long totalCents) {
        return new ShopOrder()
                .setId(id)
                .setCityId("cz_praha")
                .setFulfillmentStatus(ShopFulfillmentStatus.DELIVERED)
                .setEnteredPreparingAt(prep)
                .setEnteredReadyForPickupAt(ready)
                .setEnteredDeliveredAt(ready.plusMinutes(30))
                .setTotals(new ShopOrderTotals().setTotalCents(totalCents));
    }

    private static ShopOrderWorkflowEvent fulfillmentEvent(String orderId,
                                                           String actor,
                                                           ShopFulfillmentStatus to,
                                                           LocalDateTime at) {
        return new ShopOrderWorkflowEvent()
                .setOrderId(orderId)
                .setEventType(ShopOrderWorkflowEventType.FULFILLMENT_CHANGED)
                .setActorLogin(actor)
                .setToStatus(to)
                .setOccurredAt(at);
    }
}
