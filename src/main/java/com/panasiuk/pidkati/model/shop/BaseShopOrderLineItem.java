package com.panasiuk.pidkati.model.shop;

import org.springframework.data.annotation.Transient;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal immutable-by-contract shape of any order line.
 * Extended line models can add pricing breakdown and option snapshots.
 */
public class BaseShopOrderLineItem {

    private String productId;
    private int quantity;
    /** Unit price in minor currency (e.g. CZK haler). */
    private long unitPriceCents;
    private String nameSnapshot;
    /** Live catalog names for UI locale switching; not persisted. */
    @Transient
    private Map<String, String> names = new LinkedHashMap<>();

    public String getProductId() {
        return productId;
    }

    public BaseShopOrderLineItem setProductId(String productId) {
        this.productId = productId;
        return this;
    }

    public int getQuantity() {
        return quantity;
    }

    public BaseShopOrderLineItem setQuantity(int quantity) {
        this.quantity = quantity;
        return this;
    }

    public long getUnitPriceCents() {
        return unitPriceCents;
    }

    public BaseShopOrderLineItem setUnitPriceCents(long unitPriceCents) {
        this.unitPriceCents = unitPriceCents;
        return this;
    }

    public String getNameSnapshot() {
        return nameSnapshot;
    }

    public BaseShopOrderLineItem setNameSnapshot(String nameSnapshot) {
        this.nameSnapshot = nameSnapshot;
        return this;
    }

    public Map<String, String> getNames() {
        return names;
    }

    public BaseShopOrderLineItem setNames(Map<String, String> names) {
        this.names = names != null ? names : new LinkedHashMap<>();
        return this;
    }
}

