package com.panasiuk.pidkati.model.shop;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "shop_orders")
public class ShopOrder {

    @Id
    private String id;

    /**
     * Optimistic concurrency version for booking updates. Defaults to {@code 0} on legacy orders.
     */
    private long version;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    private String cityId;
    /** Selected branch (frontend-defined, e.g. {@code ua_kyiv__podil}); null when not applicable. */
    private String branchId;
    private String customerUserLogin;

    /** Guest customer data for venue phone orders when no registered user matches the phone. */
    private String guestCustomerPhone;
    private String guestCustomerFirstName;
    private String guestCustomerLastName;

    /**
     * App language the customer selected on the site at checkout time (e.g. {@code uk}, {@code cs},
     * {@code en}). Stored so venue operators know which language to speak when calling the customer.
     * {@code null} for staff-created phone orders.
     */
    private String customerLocale;

    /** How many people the order is for (chopsticks, sides, etc.). */
    private Integer partySize;

    private ShopPaymentMethod paymentMethod;
    private ShopPaymentStatus paymentStatus;
    private ShopFulfillmentStatus fulfillmentStatus;

    /**
     * Bill denomination the customer will pay with (cash on delivery only), in minor units.
     * Used to compute change float for the courier. {@code null} for non-cash / legacy orders.
     */
    private Long cashTenderedCents;

    /**
     * Amount actually paid by card at checkout (snapshot of {@code totals.totalCents} when the Stripe
     * payment is confirmed). Used to compute the surcharge still due at delivery when add-ons are added
     * after a card payment: {@code dueAtDelivery = totalCents - paidAmountCents}.
     */
    private long paidAmountCents;

    /**
     * When a courier collects a post-payment surcharge (card order amended after Stripe), records when
     * the extra amount was received. {@code paidAmountCents} is bumped to {@code totals.totalCents}
     * plus any {@link #cashRefundedToCustomerCents} already handed back.
     */
    private LocalDateTime surchargeCollectedAt;

    /**
     * Cash already handed back to the customer after a card-paid total went down (unused delivery fee
     * when switching to pickup, cheaper zone, etc.). Stripe capture is unchanged; this is till cash.
     */
    private long cashRefundedToCustomerCents;

    /**
     * {@code true} while card checkout is awaiting Stripe payment; hidden from customer and venue lists.
     */
    private boolean draft;

    /**
     * Booking lifecycle for the new pending-order flow. {@code null} on legacy orders.
     */
    private BookingStatus bookingStatus;

    /**
     * When a {@link BookingStatus#PENDING} booking stops being reservable and the expiry sweeper flips it
     * to {@link BookingStatus#EXPIRED}. {@code null} for non-booking orders.
     */
    private LocalDateTime expiresAt;

    private List<ShopOrderLineItem> items = new ArrayList<>();
    private ShopOrderTotals totals;

    private String stripePaymentIntentId;
    /**
     * Stripe Refund ids already applied to this order (partial delivery-fee refunds, etc.).
     * Used so webhook + retry cannot subtract {@link #paidAmountCents} twice.
     */
    private List<String> stripeRefundIds = new ArrayList<>();
    private String stripeCheckoutSessionId;
    /**
     * Stripe Checkout Session URL cached at creation so an active PENDING booking can be reused without
     * a round-trip to the Stripe API.
     */
    private String stripeCheckoutUrl;
    /** Correlation id returned by iikoCloud async create command. */
    private String iikoCorrelationId;
    /** Delivery/order id returned by iikoCloud. */
    private String iikoOrderId;
    /** Last iikoCloud sync error, if any. */
    private String iikoSyncError;

    private String assignedCourierLogin;

    private ShopDeliveryAddressSnapshot deliveryAddress;

    /**
     * {@link ShopFulfillmentChannel#DELIVERY} or {@link ShopFulfillmentChannel#PICKUP}.
     * {@code null} on legacy orders is treated as delivery.
     */
    private ShopFulfillmentChannel fulfillmentChannel;

    /**
     * Instant the customer wants the order delivered or ready for pickup.
     * {@code null} means as soon as possible.
     */
    private Instant desiredReadyAt;

    /** Filled when the order first enters each fulfillment stage (for analytics). */
    private LocalDateTime enteredPreparingAt;
    private LocalDateTime enteredReadyForPickupAt;
    private LocalDateTime enteredOutForDeliveryAt;
    private LocalDateTime enteredDeliveredAt;

    private ShopOrderCancellationReasonType cancellationReasonType;
    private String cancellationReasonDescription;
    private LocalDateTime cancelledAt;
    private String cancelledByLogin;
    /** Status before cancellation — used to restore the order. */
    private ShopFulfillmentStatus fulfillmentStatusBeforeCancellation;

    /**
     * Generic extension map for optional order flags/metadata, to avoid adding a dedicated
     * column per one-off attribute. Known keys:
     * <ul>
     *   <li>{@code phoneConfirmedByStaff} (Boolean) — phone confirmed on the venue screen (Quick
     *       Order sets this at creation; website orders may get it when staff ticks the checkbox).</li>
     *   <li>{@code venueQuickOrder} (Boolean) — set only when the order was created via the venue
     *       Quick Order form; used for analytics channel split.</li>
     * </ul>
     */
    private Map<String, Object> parameters;
}
