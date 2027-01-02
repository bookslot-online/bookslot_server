package com.panasiuk.pidkati.model.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import org.springframework.data.annotation.Transient;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Snapshot of one selected option for an order line.
 * Stored in order history so later catalog changes do not affect past orders.
 */
@Getter
@Setter
@Accessors(chain = true)
public class ShopOrderSelectedOptionSnapshot {

    private String groupId;
    private String groupNameSnapshot;
    private String optionId;
    private String optionNameSnapshot;
    /** Live catalog names for UI locale switching; not persisted. */
    @Transient
    private Map<String, String> names = new LinkedHashMap<>();
    /** Quantity per one base product unit. */
    private int quantity;
    /** Per-unit delta in minor currency. */
    private long priceDeltaCents;
    /**
     * {@code true} when this option was added after the card payment was confirmed, so its price is
     * still due at delivery (cash to collect from the customer).
     */
    private boolean addedAfterPayment;
    /** Staff login who added this option after the order was already created (null when part of the original order). */
    private String addedByLogin;
    /** When this option was added after creation; null when part of the original order. */
    private LocalDateTime addedAt;
}

