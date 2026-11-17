package com.panasiuk.pidkati.model.shop;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class ShopOrderLineItem extends BaseShopOrderLineItem {

    /** Base product unit price before add-ons/options. */
    private long baseUnitPriceCents;
    /** Sum of selected option deltas per one item unit. */
    private long selectedOptionsUnitDeltaCents;
    /** Explicit line total snapshot for audit/reporting. */
    private long lineTotalCents;
    /** Full option snapshot selected by customer for this line. */
    private List<ShopOrderSelectedOptionSnapshot> selectedOptions = new ArrayList<>();
    /** Cashier marked this line as placed in the delivery bag (venue packing checklist). */
    private boolean packedByVenue;
    /**
     * {@code true} when this whole line was added after the card payment was confirmed, so its price is
     * still due at delivery.
     */
    private boolean addedAfterPayment;
    /** Staff login who added this line after the order was already created (null when part of the original order). */
    private String addedByLogin;
    /** When this line was added after creation; null when part of the original order. */
    private LocalDateTime addedAt;

    /**
     * Keep fluent chaining on subclass even for base fields
     * (existing service code relies on `new ShopOrderLineItem().setProductId(...).setQuantity(...)`).
     */
    @Override
    public ShopOrderLineItem setProductId(String productId) {
        super.setProductId(productId);
        return this;
    }

    @Override
    public ShopOrderLineItem setQuantity(int quantity) {
        super.setQuantity(quantity);
        return this;
    }

    @Override
    public ShopOrderLineItem setUnitPriceCents(long unitPriceCents) {
        super.setUnitPriceCents(unitPriceCents);
        return this;
    }

    @Override
    public ShopOrderLineItem setNameSnapshot(String nameSnapshot) {
        super.setNameSnapshot(nameSnapshot);
        return this;
    }

    public ShopOrderLineItem setNames(java.util.Map<String, String> names) {
        super.setNames(names);
        return this;
    }
}
