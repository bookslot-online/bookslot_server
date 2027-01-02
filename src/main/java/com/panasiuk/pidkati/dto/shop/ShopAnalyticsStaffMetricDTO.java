package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * Per-staff metrics row in the analytics leaderboard (global view).
 * Counts are scoped to orders delivered in the selected period.
 */
@Getter
@Setter
@Accessors(chain = true)
public class ShopAnalyticsStaffMetricDTO {

    private String login;
    private String firstName;
    private String lastName;
    private List<String> roles;

    /** Orders this staff moved NEW → PREPARING (kitchen acceptance). */
    private long ordersAcceptedCount;
    /** Orders this staff moved PREPARING → READY_FOR_PICKUP. */
    private long ordersMarkedReadyCount;
    /** Orders where this staff is the assigned courier. */
    private long ordersAssignedCount;
    /** Delivered orders assigned to this courier ({@code assignedCourierLogin}). */
    private long ordersDeliveredCount;
    /** Revenue (cents) of orders assigned to and delivered for this courier. */
    private long deliveredRevenueCents;
    /** Average seconds OUT_FOR_DELIVERY → DELIVERED for orders this staff delivered; null if no samples. */
    private Double avgSecondsOutToDelivered;
    /**
     * Average seconds PREPARING → READY for kitchen staff (shift tenure on both stages); null if no samples.
     */
    private Double avgSecondsPreparingToReady;
    /** Orders cancelled by this staff in the period. */
    private long ordersCancelledCount;
    /** Add-ons/lines this staff added to already-created orders in the period. */
    private long postCreationAddonsCount;
}
