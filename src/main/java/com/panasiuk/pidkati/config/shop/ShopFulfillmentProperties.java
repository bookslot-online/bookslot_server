package com.panasiuk.pidkati.config.shop;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "shop.fulfillment")
public class ShopFulfillmentProperties {

    /** Minimum minutes from now until a scheduled slot (kitchen + courier buffer). */
    private int minLeadMinutes = 120;

    /** Slot grid in minutes (e.g. 18:00, 18:15). */
    private int slotMinutes = 15;

    /** Inclusive calendar days after today that can be booked. */
    private int maxDaysAhead = 7;
}
