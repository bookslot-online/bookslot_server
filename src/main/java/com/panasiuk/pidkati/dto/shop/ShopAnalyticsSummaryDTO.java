package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class ShopAnalyticsSummaryDTO {
    private long totalRevenueCents;
    private long deliveredOrdersCount;
    /** Orders cancelled in the selected period (global). */
    private long cancelledOrdersCount;

    /** Average seconds NEW → PREPARING; null if no samples. */
    private Double avgSecondsNewToPreparing;
    private int samplesNewToPreparing;

    private Double avgSecondsPreparingToReady;
    private int samplesPreparingToReady;

    private Double avgSecondsReadyToOut;
    private int samplesReadyToOut;

    private Double avgSecondsOutToDelivered;
    private int samplesOutToDelivered;

    private List<ShopAnalyticsDayBucketDTO> revenueByDay = new ArrayList<>();
    /** Per-day average PREPARING → READY duration; kitchen staff scope only. */
    private List<ShopAnalyticsDayBucketDTO> prepTimeByDay = new ArrayList<>();
    /** Per-day average OUT_FOR_DELIVERY → DELIVERED duration; courier staff scope only. */
    private List<ShopAnalyticsDayBucketDTO> deliveryTimeByDay = new ArrayList<>();
    /** Per-day average NEW → PREPARING duration; venue/cashier staff scope only. */
    private List<ShopAnalyticsDayBucketDTO> acceptanceTimeByDay = new ArrayList<>();

    /** Login of the staff the summary is scoped to; null means global (all staff). */
    private String staffLogin;
    /** Roles of {@link #staffLogin} when set, so the UI can show role-specific cards; null otherwise. */
    private List<String> staffRoles;

    /**
     * Orders attributed as accepted: for cashiers — actor moved to PREPARING; for cooks — enteredPreparingAt
     * during their KITCHEN shift tenure. Populated when staffLogin is set.
     */
    private long ordersAcceptedCount;
    /**
     * Orders attributed as marked ready: for cashiers — actor moved to READY_FOR_PICKUP; for cooks —
     * enteredReadyForPickupAt during their KITCHEN shift tenure. Populated when staffLogin is set.
     */
    private long ordersMarkedReadyCount;
    /** Orders where this staff is the assigned courier. Populated when staffLogin is set. */
    private long ordersAssignedCount;
    /**
     * Delivered orders assigned to this courier ({@code assignedCourierLogin}), regardless of who clicked
     * DELIVERED. Populated when staffLogin is a courier.
     */
    private long ordersDeliveredByCourierCount;
    /** Revenue (cents) of orders assigned to and delivered for this courier. Populated when staffLogin is set. */
    private long deliveredRevenueCents;
    /** Orders cancelled by this staff in the period. Populated when staffLogin is set. */
    private long ordersCancelledCount;
    /** Add-ons/lines this staff added to already-created orders in the period. Populated when staffLogin is set. */
    private long postCreationAddonsCount;

    /** Per-staff leaderboard; populated only when staffLogin is null (global view). */
    private List<ShopAnalyticsStaffMetricDTO> staffLeaderboard = new ArrayList<>();

    /** Website checkout orders created in the period; global view only. */
    private ShopAnalyticsOrderChannelDTO websiteOrders;
    /** Venue quick-order form orders created in the period; global view only. */
    private ShopAnalyticsOrderChannelDTO venueQuickOrders;
}
