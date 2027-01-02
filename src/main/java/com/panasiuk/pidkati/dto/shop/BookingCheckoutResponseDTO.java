package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class BookingCheckoutResponseDTO {

    /** The booking id (same as the shop order id in the shared {@code shop_orders} collection). */
    private String bookingId;

    /** Stripe Checkout Session URL the client should redirect to. Present for CARD bookings. */
    private String stripeCheckoutUrl;

    private ShopPaymentMethod paymentMethod;
}
