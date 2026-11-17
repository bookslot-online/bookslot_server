package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.StripeConfig;
import com.panasiuk.pidkati.config.shop.ShopStripeProperties;
import com.panasiuk.pidkati.config.shop.ShopStripeReturnUrlResolver;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ShopCheckoutStripeService {

    private final StripeConfig stripeConfig;
    private final ShopStripeProperties shopStripeProperties;
    private final ShopStripeReturnUrlResolver returnUrlResolver;

    public Session createOrderPaymentSession(
            String orderId,
            long totalCents,
            String customerEmail,
            SessionCreateParams.Locale checkoutLocale,
            String returnOrigin) throws StripeException {
        SessionCreateParams params = buildOrderSessionParams(
                orderId, totalCents, customerEmail, checkoutLocale, returnOrigin);
        return stripeClient().checkout().sessions().create(params);
    }

    /**
     * Creates a Stripe Checkout Session for a booking. Metadata carries both {@code bookingId} (read by the
     * webhook to flip the booking to PAID) and {@code shopOrderId} (kept for back-compat with the legacy flow).
     */
    public Session createBookingPaymentSession(
            String bookingId,
            long totalCents,
            String customerEmail,
            SessionCreateParams.Locale checkoutLocale,
            String returnOrigin) throws StripeException {
        SessionCreateParams params = buildBookingSessionParams(
                bookingId, totalCents, customerEmail, checkoutLocale, returnOrigin);
        return stripeClient().checkout().sessions().create(params);
    }

    SessionCreateParams buildBookingSessionParams(
            String bookingId,
            long totalCents,
            String customerEmail,
            SessionCreateParams.Locale checkoutLocale,
            String returnOrigin) {
        SessionCreateParams.Builder paramsBuilder = baseParams(bookingId, totalCents, checkoutLocale, returnOrigin)
                .putMetadata("bookingId", bookingId)
                .setPaymentIntentData(
                        SessionCreateParams.PaymentIntentData.builder()
                                .putMetadata("bookingId", bookingId)
                                .putMetadata("shopOrderId", bookingId)
                                .build());
        applyCustomerEmail(paramsBuilder, customerEmail);
        return paramsBuilder.build();
    }

    private SessionCreateParams buildOrderSessionParams(
            String orderId,
            long totalCents,
            String customerEmail,
            SessionCreateParams.Locale checkoutLocale,
            String returnOrigin) {
        SessionCreateParams.Builder paramsBuilder = baseParams(orderId, totalCents, checkoutLocale, returnOrigin)
                .putMetadata("shopOrderId", orderId)
                .setPaymentIntentData(
                        SessionCreateParams.PaymentIntentData.builder()
                                .putMetadata("shopOrderId", orderId)
                                .build());
        applyCustomerEmail(paramsBuilder, customerEmail);
        return paramsBuilder.build();
    }

    private SessionCreateParams.Builder baseParams(
            String referenceId,
            long totalCents,
            SessionCreateParams.Locale checkoutLocale,
            String returnOrigin) {
        ShopStripeReturnUrlResolver.ReturnUrls urls = returnUrlResolver.resolve(returnOrigin);
        return SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setLocale(checkoutLocale)
                .setSuccessUrl(urls.successUrl())
                .setCancelUrl(urls.cancelUrl())
                .putMetadata("shopOrderId", referenceId)
                .addLineItem(singleLineItem(referenceId, totalCents));
    }

    private SessionCreateParams.LineItem singleLineItem(String referenceId, long totalCents) {
        return SessionCreateParams.LineItem.builder()
                .setQuantity(1L)
                .setPriceData(
                        SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(shopStripeProperties.getCurrency())
                                .setUnitAmount(totalCents)
                                .setProductData(
                                        SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                                .setName("Sushiboss order " + referenceId)
                                                .build())
                                .build())
                .build();
    }

    private static void applyCustomerEmail(SessionCreateParams.Builder paramsBuilder, String customerEmail) {
        if (customerEmail != null && !customerEmail.isBlank()) {
            paramsBuilder.setCustomerEmail(customerEmail.trim());
        }
    }

    private StripeClient stripeClient() {
        return new StripeClient(stripeConfig.getSecretKey());
    }
}
