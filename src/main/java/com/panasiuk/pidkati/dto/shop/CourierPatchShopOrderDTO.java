package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CourierPatchShopOrderDTO {

    private ShopFulfillmentStatus fulfillmentStatus;
    /** For collect-on-delivery (cash / terminal) only: mark payment collected after delivery. */
    private Boolean markPaid;
    /** For card orders with a post-payment surcharge: courier confirms extra amount collected. */
    private Boolean markSurchargeCollected;
    /**
     * Courier confirms unused card overpay was returned in cash at the door.
     * {@code false} clears the confirmation before delivery is marked complete.
     */
    private Boolean cashCreditReturned;
}
