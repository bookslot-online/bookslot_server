package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.ShopAnalyticsDayBucketDTO;
import com.panasiuk.pidkati.dto.shop.ShopAnalyticsOrderChannelDTO;
import com.panasiuk.pidkati.dto.shop.ShopAnalyticsStaffDTO;
import com.panasiuk.pidkati.dto.shop.ShopAnalyticsStaffMetricDTO;
import com.panasiuk.pidkati.dto.shop.ShopAnalyticsSummaryDTO;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderTotals;
import com.panasiuk.pidkati.model.shop.ShopOrderWorkflowEvent;
import com.panasiuk.pidkati.model.shop.ShopOrderWorkflowEventType;
import com.panasiuk.pidkati.model.shop.ShopVenueShift;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.shop.ShopOrderWorkflowEventRepository;
import com.panasiuk.pidkati.repository.shop.ShopVenueShiftRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Shop analytics summary and staff leaderboard.
 * <p>
 * Attribution is role-exclusive (business rule: one operational role per person):
 * <ul>
 *   <li>{@code KITCHEN} — shift tenure ∩ order stage timestamps (cooks do not click status buttons)</li>
 *   <li>{@code VENUE}/{@code ADMIN} — workflow {@code actorLogin}</li>
 *   <li>{@code COURIER} — assignment + delivered transitions</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class ShopAnalyticsService {

    /** Roles that may act on shop orders and are relevant for the analytics staff picker. */
    private static final List<String> SHOP_STAFF_ROLES =
            List.of("VENUE", "COURIER", "KITCHEN", "ADMIN", "SUPERADMIN", "ANALYST");

    private static final String ROLE_KITCHEN = "KITCHEN";
    private static final String ROLE_COURIER = "COURIER";
    private static final String ROLE_VENUE = "VENUE";
    private static final String ROLE_ADMIN = "ADMIN";
    private static final String ROLE_SUPERADMIN = "SUPERADMIN";

    private final ShopOrderRepository shopOrderRepository;
    private final ShopOrderWorkflowEventRepository workflowEventRepository;
    private final ShopVenueShiftRepository shopVenueShiftRepository;
    private final UserRepository userRepository;

    /** Global summary across all staff (backward compatible). */
    public ShopAnalyticsSummaryDTO summary(LocalDateTime fromInclusive, LocalDateTime toInclusive) {
        return summary(fromInclusive, toInclusive, null);
    }

    /** Summary scoped to a single staff member when {@code staffLogin} is non-null. */
    public ShopAnalyticsSummaryDTO summary(LocalDateTime fromInclusive, LocalDateTime toInclusive, String staffLogin) {
        if (StringUtils.isNotBlank(staffLogin)) {
            return staffScopedSummary(fromInclusive, toInclusive, staffLogin.trim());
        }
        return globalSummary(fromInclusive, toInclusive);
    }

    /** Active staff members available in the analytics filter dropdown. */
    public List<ShopAnalyticsStaffDTO> listStaff() {
        return userRepository.findActiveByRoles(SHOP_STAFF_ROLES).stream()
                .map(this::toStaffDto)
                .sorted(STAFF_DISPLAY_ORDER)
                .toList();
    }

    private ShopAnalyticsSummaryDTO globalSummary(LocalDateTime from, LocalDateTime to) {
        List<ShopOrder> delivered = shopOrderRepository.findDeliveredCompletedInPeriod(from, to);
        Map<String, List<ShopOrderWorkflowEvent>> eventsByOrder = loadEventsByOrder(delivered);
        List<ShopOrderWorkflowEvent> cancellationEvents =
                workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                        ShopOrderWorkflowEventType.ORDER_CANCELLED, from, to);
        List<ShopOrder> cancelledOrders = shopOrderRepository.findCancelledInPeriod(from, to);

        ShopAnalyticsSummaryDTO dto = new ShopAnalyticsSummaryDTO();
        dto.setCancelledOrdersCount(cancelledOrders.size());
        computeCoreMetrics(dto, delivered);
        dto.setStaffLeaderboard(buildLeaderboard(from, to, delivered, eventsByOrder, cancellationEvents));
        fillOrderChannelStats(dto, from, to);
        return dto;
    }

    private ShopAnalyticsSummaryDTO staffScopedSummary(LocalDateTime from, LocalDateTime to, String staffLogin) {
        List<String> roles = resolveRoles(staffLogin);
        OperationalRole opRole = resolveOperationalRole(roles);

        ShopAnalyticsSummaryDTO dto = new ShopAnalyticsSummaryDTO();
        dto.setStaffLogin(staffLogin);
        dto.setStaffRoles(roles);

        return switch (opRole) {
            case KITCHEN -> fillKitchenStaffSummary(dto, from, to, staffLogin);
            case VENUE -> fillVenueStaffSummary(dto, from, to, staffLogin);
            case COURIER -> fillCourierStaffSummary(dto, from, to, staffLogin);
            case OTHER -> dto;
        };
    }

    /**
     * Kitchen cook: stage timestamps in [from, to], attributed by kitchen shift tenure.
     *
     * <ul>
     *   <li>Accepted = PREPARING while cook was on kitchen shift</li>
     *   <li>Marked ready = READY while cook was on kitchen shift</li>
     *   <li>Prepared-dishes revenue and both day-charts bucket by READY day (not delivery day),
     *       so "Дохід по днях" and "Середній час приготування" stay aligned</li>
     *   <li>Prep duration = PREPARING→READY when both stamps exist</li>
     * </ul>
     */
    private ShopAnalyticsSummaryDTO fillKitchenStaffSummary(ShopAnalyticsSummaryDTO dto,
                                                            LocalDateTime from,
                                                            LocalDateTime to,
                                                            String staffLogin) {
        List<KitchenShiftTenure> tenures =
                KitchenShiftTenure.forLogin(shopVenueShiftRepository.findByMembersLogin(staffLogin), staffLogin);
        List<ShopOrder> stageOrders = shopOrderRepository.findWithKitchenStagesInPeriod(from, to);
        List<ShopOrder> cancelledOrders = shopOrderRepository.findCancelledInPeriod(from, to);

        long accepted = 0;
        long markedReady = 0;
        long revenue = 0;
        List<Double> prepSeconds = new ArrayList<>();
        TreeMap<LocalDate, long[]> readyValueByDay = new TreeMap<>();
        TreeMap<LocalDate, Long> readyCountByDay = new TreeMap<>();
        TreeMap<LocalDate, List<Double>> prepDurationsByDay = new TreeMap<>();

        for (ShopOrder o : stageOrders) {
            boolean prepHit = timestampInPeriod(o.getEnteredPreparingAt(), from, to)
                    && KitchenShiftTenure.wasOnKitchenAt(tenures, o.getCityId(), o.getEnteredPreparingAt());
            boolean readyHit = timestampInPeriod(o.getEnteredReadyForPickupAt(), from, to)
                    && KitchenShiftTenure.wasOnKitchenAt(tenures, o.getCityId(), o.getEnteredReadyForPickupAt());
            if (!prepHit && !readyHit) {
                continue;
            }
            if (prepHit) {
                accepted++;
            }
            if (readyHit) {
                markedReady++;
                LocalDate readyDay = o.getEnteredReadyForPickupAt().toLocalDate();
                long total = orderTotal(o);
                revenue += total;
                readyCountByDay.merge(readyDay, 1L, Long::sum);
                long[] dayAgg = readyValueByDay.computeIfAbsent(readyDay, __ -> new long[2]);
                dayAgg[0] += total;
                dayAgg[1] += 1;

                // Duration for average only — order count still uses readyCountByDay above.
                Double duration = secondsBetween(o.getEnteredPreparingAt(), o.getEnteredReadyForPickupAt(), false);
                if (duration != null) {
                    prepSeconds.add(duration);
                    prepDurationsByDay.computeIfAbsent(readyDay, __ -> new ArrayList<>()).add(duration);
                }
            }
        }

        long cancelled = cancelledOrders.stream()
                .filter(o -> KitchenShiftTenure.wasOnKitchenAt(tenures, o.getCityId(), o.getCancelledAt()))
                .count();

        dto.setOrdersAcceptedCount(accepted);
        dto.setOrdersMarkedReadyCount(markedReady);
        dto.setOrdersCancelledCount(cancelled);
        dto.setCancelledOrdersCount(cancelled);
        // Primary volume for kitchen charts/avg = marked ready (prepared dishes), not delivery.
        dto.setDeliveredOrdersCount(markedReady);
        dto.setTotalRevenueCents(revenue);
        dto.setRevenueByDay(toDayBuckets(readyValueByDay));
        dto.setPrepTimeByDay(toCountAndAvgDayBuckets(readyCountByDay, prepDurationsByDay));
        dto.setOrdersAssignedCount(0);
        dto.setOrdersDeliveredByCourierCount(0);
        dto.setDeliveredRevenueCents(0);
        dto.setPostCreationAddonsCount(0);
        if (!prepSeconds.isEmpty()) {
            dto.setAvgSecondsPreparingToReady(average(prepSeconds));
            dto.setSamplesPreparingToReady(prepSeconds.size());
        }
        return dto;
    }

    /** Cashier / admin: attribution by workflow actor on delivered orders in the period. */
    private ShopAnalyticsSummaryDTO fillVenueStaffSummary(ShopAnalyticsSummaryDTO dto,
                                                          LocalDateTime from,
                                                          LocalDateTime to,
                                                          String staffLogin) {
        List<ShopOrder> delivered = shopOrderRepository.findDeliveredCompletedInPeriod(from, to);
        Map<String, List<ShopOrderWorkflowEvent>> eventsByOrder = loadEventsByOrder(delivered);
        List<ShopOrderWorkflowEvent> cancellationEvents =
                workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                        ShopOrderWorkflowEventType.ORDER_CANCELLED, from, to);

        List<ShopOrder> scoped = filterByActorOrAssignment(delivered, eventsByOrder, staffLogin);
        computeCoreMetrics(dto, scoped);
        computeActorRoleMetrics(dto, scoped, eventsByOrder, cancellationEvents, staffLogin);
        dto.setCancelledOrdersCount(dto.getOrdersCancelledCount());
        dto.setAcceptanceTimeByDay(toAcceptanceTimeDayBuckets(scoped));
        return dto;
    }

    /**
     * Courier: attribution by {@code assignedCourierLogin}, not by who clicked DELIVERED
     * (venue/admin may confirm delivery in the UI while the order remains assigned to the courier).
     *
     * <p>Mirrors kitchen READY attribution: value + day-charts bucket by the DELIVERED timestamp;
     * average speed is OUT_FOR_DELIVERY → DELIVERED when both stamps exist.
     */
    private ShopAnalyticsSummaryDTO fillCourierStaffSummary(ShopAnalyticsSummaryDTO dto,
                                                            LocalDateTime from,
                                                            LocalDateTime to,
                                                            String staffLogin) {
        List<ShopOrder> delivered = shopOrderRepository.findDeliveredCompletedInPeriod(from, to);
        List<ShopOrder> assigned = delivered.stream()
                .filter(o -> isAssignedCourier(o, staffLogin))
                .toList();
        List<ShopOrderWorkflowEvent> cancellationEvents =
                workflowEventRepository.findByEventTypeAndOccurredAtBetween(
                        ShopOrderWorkflowEventType.ORDER_CANCELLED, from, to);

        long revenue = 0;
        long deliveredCount = 0;
        List<Double> deliverySeconds = new ArrayList<>();
        TreeMap<LocalDate, long[]> valueByDay = new TreeMap<>();
        TreeMap<LocalDate, Long> countByDay = new TreeMap<>();
        TreeMap<LocalDate, List<Double>> durationsByDay = new TreeMap<>();

        for (ShopOrder o : assigned) {
            LocalDateTime deliveredAt = effectiveDeliveredAt(o);
            if (deliveredAt == null || !timestampInPeriod(deliveredAt, from, to)) {
                continue;
            }
            LocalDate day = deliveredAt.toLocalDate();
            long total = orderTotal(o);
            deliveredCount++;
            revenue += total;
            countByDay.merge(day, 1L, Long::sum);
            long[] dayAgg = valueByDay.computeIfAbsent(day, __ -> new long[2]);
            dayAgg[0] += total;
            dayAgg[1] += 1;

            Double duration = secondsBetween(o.getEnteredOutForDeliveryAt(), deliveredAt, false);
            if (duration != null) {
                deliverySeconds.add(duration);
                durationsByDay.computeIfAbsent(day, __ -> new ArrayList<>()).add(duration);
            }
        }

        dto.setOrdersAssignedCount(deliveredCount);
        dto.setOrdersDeliveredByCourierCount(deliveredCount);
        dto.setDeliveredRevenueCents(revenue);
        dto.setTotalRevenueCents(revenue);
        dto.setDeliveredOrdersCount(deliveredCount);
        dto.setOrdersAcceptedCount(0);
        dto.setOrdersMarkedReadyCount(0);
        dto.setPostCreationAddonsCount(0);
        dto.setOrdersCancelledCount(cancellationEvents.stream()
                .filter(ev -> staffLogin.equals(ev.getActorLogin()))
                .count());
        dto.setCancelledOrdersCount(dto.getOrdersCancelledCount());
        dto.setRevenueByDay(toDayBuckets(valueByDay));
        dto.setDeliveryTimeByDay(toCountAndAvgDayBuckets(countByDay, durationsByDay));
        if (!deliverySeconds.isEmpty()) {
            dto.setAvgSecondsOutToDelivered(average(deliverySeconds));
            dto.setSamplesOutToDelivered(deliverySeconds.size());
        }
        return dto;
    }

    private ShopAnalyticsStaffDTO toStaffDto(User u) {
        return new ShopAnalyticsStaffDTO()
                .setLogin(u.getLogin())
                .setFirstName(u.getFirstName())
                .setLastName(u.getLastName())
                .setRoles(u.getRoles());
    }

    private static final Comparator<ShopAnalyticsStaffDTO> STAFF_DISPLAY_ORDER =
            Comparator.comparing(ShopAnalyticsStaffDTO::getLastName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(ShopAnalyticsStaffDTO::getFirstName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(ShopAnalyticsStaffDTO::getLogin, String.CASE_INSENSITIVE_ORDER);

    private List<String> resolveRoles(String login) {
        return userRepository.findById(login)
                .map(User::getRoles)
                .orElseGet(List::of);
    }

    /**
     * Single operational role for analytics (business: a person is not both cook and cashier).
     * Priority if data is dirty: COURIER → KITCHEN → VENUE/ADMIN.
     */
    static OperationalRole resolveOperationalRole(List<String> roles) {
        if (CollectionUtils.isEmpty(roles)) {
            return OperationalRole.OTHER;
        }
        if (roles.contains(ROLE_COURIER)) {
            return OperationalRole.COURIER;
        }
        if (roles.contains(ROLE_KITCHEN)) {
            return OperationalRole.KITCHEN;
        }
        if (roles.contains(ROLE_VENUE) || roles.contains(ROLE_ADMIN) || roles.contains(ROLE_SUPERADMIN)) {
            return OperationalRole.VENUE;
        }
        return OperationalRole.OTHER;
    }

    private Map<String, List<ShopOrderWorkflowEvent>> loadEventsByOrder(List<ShopOrder> orders) {
        if (orders.isEmpty()) {
            return Map.of();
        }
        List<String> orderIds = orders.stream().map(ShopOrder::getId).toList();
        Map<String, List<ShopOrderWorkflowEvent>> byOrder = new HashMap<>();
        for (ShopOrderWorkflowEvent e : workflowEventRepository.findByOrderIdIn(orderIds)) {
            byOrder.computeIfAbsent(e.getOrderId(), __ -> new ArrayList<>()).add(e);
        }
        return byOrder;
    }

    private List<ShopOrder> filterByActorOrAssignment(List<ShopOrder> orders,
                                                     Map<String, List<ShopOrderWorkflowEvent>> eventsByOrder,
                                                     String staffLogin) {
        Set<String> touchedIds = touchedOrderIds(eventsByOrder, staffLogin);
        List<ShopOrder> scoped = new ArrayList<>();
        for (ShopOrder o : orders) {
            if (touchedIds.contains(o.getId())) {
                scoped.add(o);
            }
        }
        return scoped;
    }

    private Set<String> touchedOrderIds(Map<String, List<ShopOrderWorkflowEvent>> eventsByOrder, String staffLogin) {
        Set<String> ids = new HashSet<>();
        for (var e : eventsByOrder.values()) {
            for (ShopOrderWorkflowEvent ev : e) {
                if (ev.getEventType() == ShopOrderWorkflowEventType.FULFILLMENT_CHANGED
                        && staffLogin.equals(ev.getActorLogin())) {
                    ids.add(ev.getOrderId());
                }
            }
        }
        return ids;
    }

    private static boolean isAssignedCourier(ShopOrder o, String login) {
        return login != null && login.equals(o.getAssignedCourierLogin());
    }

    private static boolean isDelivered(ShopOrder o) {
        return o.getFulfillmentStatus() == ShopFulfillmentStatus.DELIVERED
                || o.getEnteredDeliveredAt() != null;
    }

    private static boolean timestampInPeriod(LocalDateTime at, LocalDateTime from, LocalDateTime to) {
        return at != null && !at.isBefore(from) && !at.isAfter(to);
    }

    private void computeCoreMetrics(ShopAnalyticsSummaryDTO dto, List<ShopOrder> orders) {
        long revenue = 0;
        List<Double> newToPrep = new ArrayList<>();
        List<Double> prepToReady = new ArrayList<>();
        List<Double> readyToOut = new ArrayList<>();
        List<Double> outToDel = new ArrayList<>();
        TreeMap<LocalDate, long[]> byDay = new TreeMap<>();

        for (ShopOrder o : orders) {
            revenue += orderTotal(o);
            accumulateByDay(byDay, o);
            collectSeconds(o.getCreatedAt(), o.getEnteredPreparingAt(), newToPrep);
            collectSeconds(o.getEnteredPreparingAt(), o.getEnteredReadyForPickupAt(), prepToReady);
            collectSeconds(o.getEnteredReadyForPickupAt(), o.getEnteredOutForDeliveryAt(), readyToOut);
            collectSeconds(o.getEnteredOutForDeliveryAt(), o.getEnteredDeliveredAt(), outToDel);
            if (o.getEnteredDeliveredAt() == null && o.getFulfillmentStatus() == ShopFulfillmentStatus.DELIVERED) {
                collectSeconds(o.getEnteredOutForDeliveryAt(), o.getUpdatedAt(), outToDel);
            }
        }

        dto.setTotalRevenueCents(revenue);
        dto.setDeliveredOrdersCount(orders.size());
        dto.setAvgSecondsNewToPreparing(average(newToPrep));
        dto.setSamplesNewToPreparing(newToPrep.size());
        dto.setAvgSecondsPreparingToReady(average(prepToReady));
        dto.setSamplesPreparingToReady(prepToReady.size());
        dto.setAvgSecondsReadyToOut(average(readyToOut));
        dto.setSamplesReadyToOut(readyToOut.size());
        dto.setAvgSecondsOutToDelivered(average(outToDel));
        dto.setSamplesOutToDelivered(outToDel.size());
        dto.setRevenueByDay(toDayBuckets(byDay));
    }

    private static long orderTotal(ShopOrder o) {
        ShopOrderTotals totals = o.getTotals();
        return totals != null ? totals.getTotalCents() : 0;
    }

    private static void accumulateByDay(TreeMap<LocalDate, long[]> byDay, ShopOrder o) {
        LocalDateTime delivered = effectiveDeliveredAt(o);
        if (delivered == null) {
            return;
        }
        LocalDate d = delivered.toLocalDate();
        long[] agg = byDay.computeIfAbsent(d, __ -> new long[2]);
        agg[0] += orderTotal(o);
        agg[1] += 1;
    }

    private void fillOrderChannelStats(ShopAnalyticsSummaryDTO dto, LocalDateTime from, LocalDateTime to) {
        List<ShopOrder> created = shopOrderRepository.findCreatedInPeriod(from, to);
        ShopAnalyticsOrderChannelDTO website = new ShopAnalyticsOrderChannelDTO();
        ShopAnalyticsOrderChannelDTO venueQuick = new ShopAnalyticsOrderChannelDTO();
        TreeMap<LocalDate, long[]> websiteByDay = new TreeMap<>();
        TreeMap<LocalDate, long[]> venueByDay = new TreeMap<>();

        for (ShopOrder o : created) {
            boolean venue = isVenueQuickOrder(o);
            ShopAnalyticsOrderChannelDTO channel = venue ? venueQuick : website;
            TreeMap<LocalDate, long[]> byDay = venue ? venueByDay : websiteByDay;

            channel.setOrdersCreatedCount(channel.getOrdersCreatedCount() + 1);
            channel.setTotalRevenueCents(channel.getTotalRevenueCents() + orderTotal(o));
            accumulateCreatedByDay(byDay, o);

            if (o.getFulfillmentStatus() == ShopFulfillmentStatus.CANCELLED) {
                channel.setCancelledCount(channel.getCancelledCount() + 1);
            }
            if (isDelivered(o)) {
                channel.setDeliveredCount(channel.getDeliveredCount() + 1);
            }
        }

        website.setOrdersByDay(toDayBuckets(websiteByDay));
        venueQuick.setOrdersByDay(toDayBuckets(venueByDay));
        dto.setWebsiteOrders(website);
        dto.setVenueQuickOrders(venueQuick);
    }

    private static void accumulateCreatedByDay(TreeMap<LocalDate, long[]> byDay, ShopOrder o) {
        if (o.getCreatedAt() == null) {
            return;
        }
        LocalDate d = o.getCreatedAt().toLocalDate();
        long[] agg = byDay.computeIfAbsent(d, __ -> new long[2]);
        agg[0] += orderTotal(o);
        agg[1] += 1;
    }

  private static boolean isVenueQuickOrder(ShopOrder o) {
        if (readBooleanParameter(o, "venueQuickOrder")) {
            return true;
        }
        String customerLogin = o.getCustomerUserLogin();
        if (customerLogin != null && customerLogin.startsWith("phone")) {
            return true;
        }
        if ((customerLogin == null || customerLogin.isBlank())
                && o.getGuestCustomerPhone() != null
                && !o.getGuestCustomerPhone().isBlank()) {
            return true;
        }
        return false;
    }

    private static boolean readBooleanParameter(ShopOrder o, String key) {
        if (o.getParameters() == null) {
            return false;
        }
        Object flag = o.getParameters().get(key);
        if (flag instanceof Boolean enabled) {
            return enabled;
        }
        return flag != null && Boolean.parseBoolean(String.valueOf(flag));
    }

    private static List<ShopAnalyticsDayBucketDTO> toDayBuckets(TreeMap<LocalDate, long[]> byDay) {
        List<ShopAnalyticsDayBucketDTO> buckets = new ArrayList<>();
        for (var e : byDay.entrySet()) {
            buckets.add(new ShopAnalyticsDayBucketDTO()
                    .setDay(e.getKey())
                    .setRevenueCents(e.getValue()[0])
                    .setOrdersCount(e.getValue()[1]));
        }
        return buckets;
    }

    /** Per-day average NEW → PREPARING duration for venue/cashier charts. */
    private static List<ShopAnalyticsDayBucketDTO> toAcceptanceTimeDayBuckets(List<ShopOrder> orders) {
        TreeMap<LocalDate, List<Double>> byDay = new TreeMap<>();
        for (ShopOrder o : orders) {
            List<Double> seconds = new ArrayList<>();
            collectSeconds(o.getCreatedAt(), o.getEnteredPreparingAt(), seconds);
            if (seconds.isEmpty() || o.getEnteredPreparingAt() == null) {
                continue;
            }
            byDay.computeIfAbsent(o.getEnteredPreparingAt().toLocalDate(), __ -> new ArrayList<>()).addAll(seconds);
        }
        return toAvgSecondsDayBuckets(byDay);
    }

    private static List<ShopAnalyticsDayBucketDTO> toAvgSecondsDayBuckets(TreeMap<LocalDate, List<Double>> byDay) {
        List<ShopAnalyticsDayBucketDTO> buckets = new ArrayList<>();
        for (var e : byDay.entrySet()) {
            buckets.add(new ShopAnalyticsDayBucketDTO()
                    .setDay(e.getKey())
                    .setOrdersCount(e.getValue().size())
                    .setAvgSeconds(average(e.getValue())));
        }
        return buckets;
    }

    /**
     * Day buckets where {@code ordersCount} is the event count for that day (READY / DELIVERED / …)
     * and {@code avgSeconds} is the average measurable duration among those orders.
     */
    private static List<ShopAnalyticsDayBucketDTO> toCountAndAvgDayBuckets(TreeMap<LocalDate, Long> countByDay,
                                                                          TreeMap<LocalDate, List<Double>> durationsByDay) {
        List<ShopAnalyticsDayBucketDTO> buckets = new ArrayList<>();
        for (var e : countByDay.entrySet()) {
            List<Double> durations = durationsByDay.getOrDefault(e.getKey(), List.of());
            buckets.add(new ShopAnalyticsDayBucketDTO()
                    .setDay(e.getKey())
                    .setOrdersCount(e.getValue())
                    .setAvgSeconds(average(durations)));
        }
        return buckets;
    }

    /** Role-specific counts for venue/cashier (actor-based). Courier uses {@link #fillCourierStaffSummary}. */
    private void computeActorRoleMetrics(ShopAnalyticsSummaryDTO dto,
                                         List<ShopOrder> scopedOrders,
                                         Map<String, List<ShopOrderWorkflowEvent>> eventsByOrder,
                                         List<ShopOrderWorkflowEvent> cancellationEvents,
                                         String staffLogin) {
        long accepted = 0;
        long markedReady = 0;
        long postCreationAddons = 0;

        for (ShopOrder o : scopedOrders) {
            List<ShopOrderWorkflowEvent> events = eventsByOrder.getOrDefault(o.getId(), List.of());
            for (ShopOrderWorkflowEvent ev : events) {
                if (ev.getEventType() != ShopOrderWorkflowEventType.FULFILLMENT_CHANGED
                        || !staffLogin.equals(ev.getActorLogin())) {
                    continue;
                }
                if (ev.getToStatus() == ShopFulfillmentStatus.PREPARING) {
                    accepted++;
                }
                if (ev.getToStatus() == ShopFulfillmentStatus.READY_FOR_PICKUP) {
                    markedReady++;
                }
            }
            postCreationAddons += countPostCreationAddonsBy(o, staffLogin);
        }

        long cancelled = cancellationEvents.stream()
                .filter(ev -> staffLogin.equals(ev.getActorLogin()))
                .count();

        dto.setOrdersAcceptedCount(accepted);
        dto.setOrdersMarkedReadyCount(markedReady);
        dto.setOrdersAssignedCount(0);
        dto.setOrdersDeliveredByCourierCount(0);
        dto.setDeliveredRevenueCents(0);
        dto.setOrdersCancelledCount(cancelled);
        dto.setPostCreationAddonsCount(postCreationAddons);
    }

    private List<ShopAnalyticsStaffMetricDTO> buildLeaderboard(LocalDateTime from,
                                                              LocalDateTime to,
                                                              List<ShopOrder> delivered,
                                                              Map<String, List<ShopOrderWorkflowEvent>> eventsByOrder,
                                                              List<ShopOrderWorkflowEvent> cancellationEvents) {
        Map<String, StaffAccumulator> byLogin = new LinkedHashMap<>();
        accumulateActorLeaderboard(byLogin, delivered, eventsByOrder, cancellationEvents);
        accumulateKitchenLeaderboard(byLogin, from, to);
        return finalizeLeaderboard(byLogin);
    }

    private void accumulateActorLeaderboard(Map<String, StaffAccumulator> byLogin,
                                            List<ShopOrder> orders,
                                            Map<String, List<ShopOrderWorkflowEvent>> eventsByOrder,
                                            List<ShopOrderWorkflowEvent> cancellationEvents) {
        Map<String, OperationalRole> roleByLogin = new HashMap<>();
        for (ShopOrder o : orders) {
            // Courier delivery is by assignment, not by who clicked DELIVERED.
            if (o.getAssignedCourierLogin() != null) {
                StaffAccumulator courierAcc = ensureAccumulator(byLogin, o.getAssignedCourierLogin());
                courierAcc.ordersAssignedCount++;
                courierAcc.ordersDeliveredCount++;
                courierAcc.deliveredRevenueCents += orderTotal(o);
                collectCourierDeliverySeconds(o, courierAcc.courierDeliverySeconds);
            }
            countPostCreationAddons(o, byLogin);
            for (ShopOrderWorkflowEvent ev : eventsByOrder.getOrDefault(o.getId(), List.of())) {
                if (ev.getEventType() != ShopOrderWorkflowEventType.FULFILLMENT_CHANGED
                        || ev.getActorLogin() == null) {
                    continue;
                }
                // Kitchen cooks are credited via shift tenure, not click actor.
                if (cachedOperationalRole(roleByLogin, ev.getActorLogin()) == OperationalRole.KITCHEN) {
                    continue;
                }
                // DELIVERED clicks are not courier credit — see assignment block above.
                if (ev.getToStatus() == ShopFulfillmentStatus.DELIVERED) {
                    continue;
                }
                StaffAccumulator acc = ensureAccumulator(byLogin, ev.getActorLogin());
                accumulateTransition(acc, o, ev);
            }
        }
        for (ShopOrderWorkflowEvent ev : cancellationEvents) {
            if (ev.getActorLogin() == null) {
                continue;
            }
            if (cachedOperationalRole(roleByLogin, ev.getActorLogin()) == OperationalRole.KITCHEN) {
                continue;
            }
            ensureAccumulator(byLogin, ev.getActorLogin()).ordersCancelledCount++;
        }
    }

    private OperationalRole cachedOperationalRole(Map<String, OperationalRole> cache, String login) {
        return cache.computeIfAbsent(login, l -> resolveOperationalRole(resolveRoles(l)));
    }

    /**
     * Kitchen leaderboard: every cook on shift at PREPARING/READY (stage timestamps in period) gets full credit.
     */
    private void accumulateKitchenLeaderboard(Map<String, StaffAccumulator> byLogin,
                                              LocalDateTime from,
                                              LocalDateTime to) {
        List<ShopVenueShift> shifts = shopVenueShiftRepository.findOverlappingPeriod(from, to);
        List<KitchenShiftTenure> tenures = KitchenShiftTenure.fromShifts(shifts);
        if (tenures.isEmpty()) {
            return;
        }

        for (ShopOrder o : shopOrderRepository.findWithKitchenStagesInPeriod(from, to)) {
            boolean prepInPeriod = timestampInPeriod(o.getEnteredPreparingAt(), from, to);
            boolean readyInPeriod = timestampInPeriod(o.getEnteredReadyForPickupAt(), from, to);
            List<String> prepCooks = prepInPeriod
                    ? KitchenShiftTenure.kitchenLoginsAt(tenures, o.getCityId(), o.getEnteredPreparingAt())
                    : List.of();
            List<String> readyCooks = readyInPeriod
                    ? KitchenShiftTenure.kitchenLoginsAt(tenures, o.getCityId(), o.getEnteredReadyForPickupAt())
                    : List.of();

            for (String login : prepCooks) {
                ensureAccumulator(byLogin, login).ordersAcceptedCount++;
            }
            for (String login : readyCooks) {
                StaffAccumulator acc = ensureAccumulator(byLogin, login);
                acc.ordersMarkedReadyCount++;
                collectSeconds(o.getEnteredPreparingAt(), o.getEnteredReadyForPickupAt(), acc.prepSeconds);
            }
        }

        for (ShopOrder o : shopOrderRepository.findCancelledInPeriod(from, to)) {
            for (String login : KitchenShiftTenure.kitchenLoginsAt(tenures, o.getCityId(), o.getCancelledAt())) {
                ensureAccumulator(byLogin, login).ordersCancelledCount++;
            }
        }
    }

    private void countPostCreationAddons(ShopOrder o, Map<String, StaffAccumulator> byLogin) {
        if (o.getItems() == null) {
            return;
        }
        for (var line : o.getItems()) {
            if (line.getAddedByLogin() != null) {
                ensureAccumulator(byLogin, line.getAddedByLogin()).postCreationAddonsCount++;
            }
            if (line.getSelectedOptions() != null) {
                for (var opt : line.getSelectedOptions()) {
                    if (opt.getAddedByLogin() != null) {
                        ensureAccumulator(byLogin, opt.getAddedByLogin()).postCreationAddonsCount++;
                    }
                }
            }
        }
    }

    private long countPostCreationAddonsBy(ShopOrder o, String login) {
        if (o.getItems() == null || login == null) {
            return 0;
        }
        long count = 0;
        for (var line : o.getItems()) {
            if (login.equals(line.getAddedByLogin())) {
                count++;
            }
            if (line.getSelectedOptions() != null) {
                for (var opt : line.getSelectedOptions()) {
                    if (login.equals(opt.getAddedByLogin())) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static void accumulateTransition(StaffAccumulator acc, ShopOrder o, ShopOrderWorkflowEvent ev) {
        if (ev.getToStatus() == ShopFulfillmentStatus.PREPARING) {
            acc.ordersAcceptedCount++;
        }
        if (ev.getToStatus() == ShopFulfillmentStatus.READY_FOR_PICKUP) {
            acc.ordersMarkedReadyCount++;
        }
    }

    private static void collectCourierDeliverySeconds(ShopOrder o, List<Double> out) {
        collectSeconds(o.getEnteredOutForDeliveryAt(), o.getEnteredDeliveredAt(), out);
        if (o.getEnteredDeliveredAt() == null && o.getFulfillmentStatus() == ShopFulfillmentStatus.DELIVERED) {
            collectSeconds(o.getEnteredOutForDeliveryAt(), o.getUpdatedAt(), out);
        }
    }

    private StaffAccumulator ensureAccumulator(Map<String, StaffAccumulator> byLogin, String login) {
        if (login == null) {
            return null;
        }
        return byLogin.computeIfAbsent(login, __ -> new StaffAccumulator());
    }

    private List<ShopAnalyticsStaffMetricDTO> finalizeLeaderboard(Map<String, StaffAccumulator> byLogin) {
        List<ShopAnalyticsStaffMetricDTO> rows = new ArrayList<>();
        for (var e : byLogin.entrySet()) {
            StaffAccumulator acc = e.getValue();
            if (acc.isEmpty()) {
                continue;
            }
            User u = userRepository.findById(e.getKey()).orElse(null);
            rows.add(new ShopAnalyticsStaffMetricDTO()
                    .setLogin(e.getKey())
                    .setFirstName(u != null ? u.getFirstName() : null)
                    .setLastName(u != null ? u.getLastName() : null)
                    .setRoles(u != null ? u.getRoles() : List.of())
                    .setOrdersAcceptedCount(acc.ordersAcceptedCount)
                    .setOrdersMarkedReadyCount(acc.ordersMarkedReadyCount)
                    .setOrdersAssignedCount(acc.ordersAssignedCount)
                    .setOrdersDeliveredCount(acc.ordersDeliveredCount)
                    .setDeliveredRevenueCents(acc.deliveredRevenueCents)
                    .setAvgSecondsOutToDelivered(average(acc.courierDeliverySeconds))
                    .setAvgSecondsPreparingToReady(average(acc.prepSeconds))
                    .setOrdersCancelledCount(acc.ordersCancelledCount)
                    .setPostCreationAddonsCount(acc.postCreationAddonsCount));
        }
        rows.sort(Comparator.comparingLong(ShopAnalyticsStaffMetricDTO::getOrdersDeliveredCount).reversed()
                .thenComparingLong(ShopAnalyticsStaffMetricDTO::getOrdersAcceptedCount).reversed()
                .thenComparing(ShopAnalyticsStaffMetricDTO::getLogin, String.CASE_INSENSITIVE_ORDER));
        return rows;
    }

    private static LocalDateTime effectiveDeliveredAt(ShopOrder o) {
        if (o.getEnteredDeliveredAt() != null) {
            return o.getEnteredDeliveredAt();
        }
        if (o.getFulfillmentStatus() == ShopFulfillmentStatus.DELIVERED && o.getUpdatedAt() != null) {
            return o.getUpdatedAt();
        }
        return null;
    }

    private static void collectSeconds(LocalDateTime a, LocalDateTime b, List<Double> out) {
        Double seconds = secondsBetween(a, b, false);
        if (seconds != null) {
            out.add(seconds);
        }
    }

    /** Like {@link #collectSeconds} but returns the value (or null). */
    private static Double secondsBetween(LocalDateTime a, LocalDateTime b, boolean allowEqual) {
        if (a == null || b == null) {
            return null;
        }
        if (allowEqual ? b.isBefore(a) : !b.isAfter(a)) {
            return null;
        }
        return (double) ChronoUnit.SECONDS.between(a, b);
    }

    private static Double average(List<Double> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }

    enum OperationalRole {
        KITCHEN,
        VENUE,
        COURIER,
        OTHER
    }

    /** Mutable per-staff counters used while building the leaderboard. */
    private static final class StaffAccumulator {
        long ordersAcceptedCount;
        long ordersMarkedReadyCount;
        long ordersAssignedCount;
        long ordersDeliveredCount;
        long deliveredRevenueCents;
        long ordersCancelledCount;
        long postCreationAddonsCount;
        final List<Double> courierDeliverySeconds = new ArrayList<>();
        final List<Double> prepSeconds = new ArrayList<>();

        boolean isEmpty() {
            return ordersAcceptedCount == 0 && ordersMarkedReadyCount == 0
                    && ordersAssignedCount == 0 && ordersDeliveredCount == 0
                    && ordersCancelledCount == 0 && postCreationAddonsCount == 0;
        }
    }
}
