package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.*;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class ShopOrderDTO {

    private String id;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String cityId;
    /** Venue branch that owns the order (pickup snapshot); null on legacy rows. */
    private String branchId;
    private String customerUserLogin;
    private ShopPaymentMethod paymentMethod;
    private ShopPaymentStatus paymentStatus;
    private ShopFulfillmentStatus fulfillmentStatus;
    private List<ShopOrderLineItem> items = new ArrayList<>();
    private ShopOrderTotals totals;
    /** Amount paid by card at checkout; surcharge after this is due at delivery. */
    private long paidAmountCents;
    /** {@code true} when add-ons were added after card payment and a surcharge is due at delivery. */
    private boolean surchargeDueAtDelivery;
    /** Set when courier confirms collection of a post-payment card surcharge. */
    private java.time.LocalDateTime surchargeCollectedAt;
    /** Cash already handed back after a card-paid total went down. */
    private long cashRefundedToCustomerCents;
    /** Remaining cash to return at handover ({@code effectivePaid − total}). */
    private long cashCreditDueCents;
    private String stripeCheckoutSessionId;
    private String assignedCourierLogin;
    /** Present only right after create when paying by card. */
    private String stripeCheckoutUrl;

    private ShopDeliveryAddressSnapshot deliveryAddress;

    /** {@code null} on legacy orders — treat as delivery. */
    private ShopFulfillmentChannel fulfillmentChannel;

    /** {@code null} means as soon as possible. */
    private Instant desiredReadyAt;

    private LocalDateTime enteredOutForDeliveryAt;

    private ShopOrderCancellationReasonType cancellationReasonType;
    private String cancellationReasonDescription;
    private LocalDateTime cancelledAt;
    private String cancelledByLogin;
    private ShopFulfillmentStatus fulfillmentStatusBeforeCancellation;

    /** Filled for venue staff list from {@link com.panasiuk.pidkati.model.users.User}. */
    private String customerFirstName;
    private String customerLastName;
    private String customerPhone;
    /** App language the customer selected at checkout (e.g. {@code uk}, {@code cs}); null for staff phone orders. */
    private String customerLocale;

    /** How many people the order is for (venue phone orders). */
    private Integer partySize;

    /**
     * {@code true} when a venue staff member created this order via Quick Order, meaning it was
     * already confirmed with the customer by phone at creation time. Derived from the order's
     * {@code parameters.phoneConfirmedByStaff} flag.
     */
    private boolean phoneConfirmedByStaff;

    /**
     * {@code true} when staff marked the cancellation as the customer's fault. Derived from the
     * order's {@code parameters.customerAtFault} flag.
     */
    private boolean customerAtFault;

    /**
     * Cash on delivery: bill denomination the customer will pay with (minor units).
     * {@code null} when not cash or not provided (legacy).
     */
    private Long cashTenderedCents;

    /**
     * Cash on delivery: change to give the customer (= tendered − total), also the float
     * the cashier should hand the courier from the till. {@code null} when no tendered amount.
     */
    private Long changeDueCents;

    public static ShopOrderDTO fromEntity(ShopOrder o) {
        Long tendered = o.getCashTenderedCents();
        Long changeDue = null;
        if (tendered != null && o.getTotals() != null) {
            changeDue = ShopCashChange.changeDueCents(tendered, o.getTotals().getTotalCents());
        }
        long cashRefunded = Math.max(0L, o.getCashRefundedToCustomerCents());
        long totalCents = o.getTotals() != null ? o.getTotals().getTotalCents() : 0L;
        long effectivePaid = ShopDeliveryFeeSettlement.effectivePaidCents(o.getPaidAmountCents(), cashRefunded);
        boolean cardPaid = o.getPaymentMethod() == ShopPaymentMethod.CARD
                && o.getPaymentStatus() == ShopPaymentStatus.PAID;
        ShopOrderDTO dto = new ShopOrderDTO()
                .setId(o.getId())
                .setCreatedAt(o.getCreatedAt())
                .setUpdatedAt(o.getUpdatedAt())
                .setCityId(o.getCityId())
                .setBranchId(o.getBranchId())
                .setCustomerUserLogin(o.getCustomerUserLogin())
                .setPaymentMethod(o.getPaymentMethod())
                .setPaymentStatus(o.getPaymentStatus())
                .setFulfillmentStatus(o.getFulfillmentStatus())
                .setTotals(o.getTotals())
                .setPaidAmountCents(o.getPaidAmountCents())
                .setSurchargeDueAtDelivery(
                        cardPaid
                                && o.getPaidAmountCents() > 0
                                && o.getSurchargeCollectedAt() == null
                                && totalCents > effectivePaid)
                .setSurchargeCollectedAt(o.getSurchargeCollectedAt())
                .setCashRefundedToCustomerCents(cashRefunded)
                .setCashCreditDueCents(
                        cardPaid
                                ? ShopDeliveryFeeSettlement.cashCreditDueCents(
                                o.getPaidAmountCents(), cashRefunded, totalCents)
                                : 0L)
                .setStripeCheckoutSessionId(o.getStripeCheckoutSessionId())
                .setAssignedCourierLogin(o.getAssignedCourierLogin())
                .setDeliveryAddress(o.getDeliveryAddress())
                .setFulfillmentChannel(ShopFulfillmentChannel.orDelivery(o.getFulfillmentChannel()))
                .setDesiredReadyAt(o.getDesiredReadyAt())
                .setEnteredOutForDeliveryAt(o.getEnteredOutForDeliveryAt())
                .setCancellationReasonType(o.getCancellationReasonType())
                .setCancellationReasonDescription(o.getCancellationReasonDescription())
                .setCancelledAt(o.getCancelledAt())
                .setCancelledByLogin(o.getCancelledByLogin())
                .setFulfillmentStatusBeforeCancellation(o.getFulfillmentStatusBeforeCancellation())
                .setPartySize(o.getPartySize())
                .setCustomerLocale(o.getCustomerLocale())
                .setPhoneConfirmedByStaff(readPhoneConfirmedByStaff(o.getParameters()))
                .setCustomerAtFault(readCustomerAtFault(o.getParameters()))
                .setCashTenderedCents(tendered)
                .setChangeDueCents(changeDue);
        if (o.getItems() != null) {
            dto.setItems(new ArrayList<>(o.getItems()));
        }
        return dto;
    }

    public static ShopOrderDTO fromEntity(ShopOrder o, Map<String, ShopProduct> catalogById) {
        ShopOrderDTO dto = fromEntity(o);
        attachCatalogNames(dto, catalogById);
        return dto;
    }

    public static void attachCatalogNames(ShopOrderDTO dto, Map<String, ShopProduct> catalogById) {
        if (dto == null || dto.getItems() == null || catalogById == null || catalogById.isEmpty()) {
            return;
        }
        for (ShopOrderLineItem line : dto.getItems()) {
            ShopProduct product = catalogById.get(line.getProductId());
            if (product != null && product.getNames() != null) {
                line.setNames(new LinkedHashMap<>(product.getNames()));
            }
            if (line.getSelectedOptions() == null) {
                continue;
            }
            for (ShopOrderSelectedOptionSnapshot opt : line.getSelectedOptions()) {
                ShopProduct option = catalogById.get(opt.getOptionId());
                if (option != null && option.getNames() != null) {
                    opt.setNames(new LinkedHashMap<>(option.getNames()));
                }
            }
        }
    }

    private static boolean readPhoneConfirmedByStaff(java.util.Map<String, Object> parameters) {
        if (parameters == null) {
            return false;
        }
        Object flag = parameters.get("phoneConfirmedByStaff");
        if (flag instanceof Boolean enabled) {
            return enabled;
        }
        return flag != null && Boolean.parseBoolean(String.valueOf(flag));
    }

    private static boolean readCustomerAtFault(java.util.Map<String, Object> parameters) {
        if (parameters == null) {
            return false;
        }
        Object flag = parameters.get("customerAtFault");
        if (flag instanceof Boolean enabled) {
            return enabled;
        }
        return flag != null && Boolean.parseBoolean(String.valueOf(flag));
    }
}
