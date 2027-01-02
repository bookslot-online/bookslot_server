package com.panasiuk.pidkati.config.shop;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Limits that prevent a single customer from stacking many unpaid
 * cash/terminal-on-delivery orders and refusing them at the door.
 *
 * <p>Two independent layers, both keyed on identity (normalized phone OR
 * customer login) and evaluated by {@code VenueCustomerOrderEligibilityService}:
 * <ol>
 *   <li><b>Outstanding cap</b> — at most {@code capForCustomer} active unpaid
 *       collect-on-delivery orders at once; the cap grows with the customer's
 *       delivered+paid history.</li>
 *   <li><b>Unpaid-delivery ban</b> — each delivered-unpaid collect-on-delivery
 *       order escalates a card-only ban; the tier is selected by the count of
 *       delivered-unpaid orders and the window restarts from the most recent.</li>
 * </ol>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "shop.venue.collect-on-delivery")
public class CollectOnDeliveryLimitsProperties {

    /** Ban duration in days, indexed by delivered-unpaid count (1-based). Last value covers 3+. */
    private List<Integer> banDurationsDays = List.of(30, 180, 365);

    /** Hours an active unpaid order counts toward the outstanding cap (safety so a stuck order can't block forever). */
    private int outstandingWindowHours = 72;

    /** Delivered+paid counts at which the outstanding cap rises to 2 and 3 (for customers with no delivered-unpaid). */
    private List<Integer> capTierThresholdsPaid = List.of(3, 11);
}
