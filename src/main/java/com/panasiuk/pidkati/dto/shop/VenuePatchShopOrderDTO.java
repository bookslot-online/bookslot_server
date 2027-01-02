package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrderCancellationReasonType;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VenuePatchShopOrderDTO {

    private ShopFulfillmentStatus fulfillmentStatus;
    private ShopOrderCancellationReasonType cancellationReasonType;
    private String cancellationReasonDescription;
    /**
     * Staff assertion that the cancellation is the customer's fault (e.g. refused an out-for-delivery
     * order, or cancelled after some items were already packed). When true and the order was an
     * unpaid collect-on-delivery order that had reached out-for-delivery (or preparing with some
     * lines packed), it counts as a loss and feeds the same abuse sanctions as a delivered-unpaid order.
     */
    private Boolean customerAtFault;
    /** Restore a cancelled order to the chosen fulfillment status. */
    private Boolean restoreCancelled;
    /** Target status when {@link #restoreCancelled} is true; defaults to inferred pre-cancel status. */
    private ShopFulfillmentStatus restoreToFulfillmentStatus;
    private String assignedCourierLogin;
    /**
     * 0-based index of the order line to toggle packing for. Preferred over
     * {@link #linePackedProductId} when duplicate product ids appear as separate lines.
     */
    private Integer linePackedIndex;
    /** Toggle packing checklist for one catalog line ({@link com.panasiuk.pidkati.model.shop.ShopOrderLineItem#getProductId()}). */
    private String linePackedProductId;
    private Boolean linePacked;
    /** Updated banknote the customer pays with (cash on delivery, unpaid orders only). */
    private Long cashTenderedCents;
    /**
     * Staff confirms unused card overpay (typically delivery fee after switching to pickup) was
     * returned in cash at handover. {@code false} clears the confirmation before the order is handed over.
     */
    private Boolean cashCreditReturned;
}
