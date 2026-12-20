package com.panasiuk.pidkati.service.stripe.impl;

import com.panasiuk.pidkati.config.StripeConfig;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingWebhookHandler;
import com.panasiuk.pidkati.service.shop.BookingService;
import com.panasiuk.pidkati.service.shop.ShopOrderService;
import com.panasiuk.pidkati.service.stripe.StripeEventIdempotencyService;
import com.panasiuk.pidkati.service.stripe.StripeWebhookService;
import com.stripe.StripeClient;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class ShopStripeWebhookServiceImpl implements StripeWebhookService {

    private static final Pattern SESSION_ID_PATTERN = Pattern.compile("(cs_[a-zA-Z0-9_]+)");

    private final StripeConfig stripeConfig;
    private final ShopOrderService shopOrderService;
    private final BookingService bookingService;
    private final StripeEventIdempotencyService eventIdempotencyService;
    private final BookslotBillingWebhookHandler bookslotBillingWebhookHandler;

    @Override
    public void handleEvent(Event event) {
        log.info("Handling Stripe webhook event: {} (id: {})", event.getType(), event.getId());
        if (event.getId() == null || event.getId().isBlank()) {
            throw new IllegalArgumentException("blank_stripe_event_id");
        }
        if (!eventIdempotencyService.tryAcquire(event.getId(), event.getType())) {
            return;
        }
        if (bookslotBillingWebhookHandler.handles(event)) {
            bookslotBillingWebhookHandler.handle(event);
            return;
        }
        switch (event.getType()) {
            case "checkout.session.completed" -> handleCheckoutSessionCompleted(event);
            case "checkout.session.expired" -> handleCheckoutSessionExpired(event);
            case "payment_intent.succeeded" -> handlePaymentIntentSucceeded(event);
            case "refund.created" -> handleRefundCreated(event);
            default -> log.debug("Ignoring Stripe event type: {}", event.getType());
        }
    }

    private void handleCheckoutSessionCompleted(Event event) {
        Session session = deserializeSession(event);
        if (session == null) {
            return;
        }
        if (!"payment".equals(session.getMode())) {
            log.debug("checkout.session.completed ignored: mode={} session={}", session.getMode(), session.getId());
            return;
        }
        String bookingId = metadata(session).get("bookingId");
        String orderId = metadata(session).get("shopOrderId");
        String target = bookingId != null ? bookingId : orderId;
        if (target == null || target.isBlank()) {
            log.debug("checkout.session.completed ignored: no booking/shopOrderId on session {}", session.getId());
            return;
        }
        String paymentIntentId = resolvePaymentIntentId(session);
        try {
            bookingService.markPaid(target, session.getId(), paymentIntentId);
            log.info("Booking {} marked PAID from Checkout Session {}", target, session.getId());
        } catch (Exception e) {
            log.error("Failed to mark booking paid from checkout session {}", session.getId(), e);
        }
    }

    private void handleCheckoutSessionExpired(Event event) {
        Session session = deserializeSession(event);
        if (session == null) {
            return;
        }
        String bookingId = metadata(session).get("bookingId");
        String orderId = metadata(session).get("shopOrderId");
        String target = bookingId != null ? bookingId : orderId;
        if (target == null || target.isBlank()) {
            return;
        }
        try {
            bookingService.markExpired(target);
            log.info("Booking {} marked EXPIRED from Checkout Session {}", target, session.getId());
        } catch (Exception e) {
            log.error("Failed to mark booking expired from checkout session {}", session.getId(), e);
        }
    }

    private void handlePaymentIntentSucceeded(Event event) {
        PaymentIntent paymentIntent = deserializePaymentIntent(event);
        if (paymentIntent == null) {
            return;
        }
        Map<String, String> metadata = paymentIntent.getMetadata();
        String orderId = metadata != null ? metadata.get("shopOrderId") : null;
        if (orderId == null || orderId.isBlank()) {
            return;
        }
        try {
            shopOrderService.markPaidFromPaymentIntentMetadata(orderId, paymentIntent.getId());
            log.info("Shop order {} marked PAID from PaymentIntent {}", orderId, paymentIntent.getId());
        } catch (Exception e) {
            log.warn("Failed to mark shop order paid from PaymentIntent {}", paymentIntent.getId(), e);
        }
    }

    private void handleRefundCreated(Event event) {
        Refund refund = deserializeRefund(event);
        if (refund == null) {
            return;
        }
        Map<String, String> metadata = refund.getMetadata();
        String orderId = metadata != null ? metadata.get("shopOrderId") : null;
        if (orderId == null || orderId.isBlank()) {
            return;
        }
        long amount = refund.getAmount() != null ? refund.getAmount() : 0L;
        try {
            shopOrderService.applyRecordedStripeRefund(orderId, refund.getId(), amount);
            log.info("Recorded Stripe refund {} on shop order {}", refund.getId(), orderId);
        } catch (Exception e) {
            log.warn("Failed to record Stripe refund {} on shop order {}", refund.getId(), orderId, e);
        }
    }

    private String resolvePaymentIntentId(Session checkoutSession) {
        String paymentIntentId = checkoutSession.getPaymentIntent();
        if (paymentIntentId == null && checkoutSession.getPaymentIntentObject() != null) {
            paymentIntentId = checkoutSession.getPaymentIntentObject().getId();
        }
        return paymentIntentId;
    }

    private static Map<String, String> metadata(Session session) {
        Map<String, String> metadata = session.getMetadata();
        return metadata != null ? metadata : Map.of();
    }

    private Session deserializeSession(Event event) {
        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (dataObj instanceof Session session) {
                return session;
            }
        } catch (Exception e) {
            log.warn("Failed to deserialize checkout Session from event {}", event.getId(), e);
        }

        String sessionId = extractSessionId(event);
        if (sessionId == null) {
            log.error("Could not determine checkout session id from event {}", event.getId());
            return null;
        }
        try {
            return stripeClient().checkout().sessions().retrieve(sessionId);
        } catch (Exception e) {
            log.error("Failed to retrieve checkout session {} from Stripe", sessionId, e);
            return null;
        }
    }

    private PaymentIntent deserializePaymentIntent(Event event) {
        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (dataObj instanceof PaymentIntent paymentIntent) {
                return paymentIntent;
            }
        } catch (Exception e) {
            log.warn("Failed to deserialize PaymentIntent from event {}", event.getId(), e);
        }
        return null;
    }

    private Refund deserializeRefund(Event event) {
        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (dataObj instanceof Refund refund) {
                return refund;
            }
        } catch (Exception e) {
            log.warn("Failed to deserialize Refund from event {}", event.getId(), e);
        }
        return null;
    }

    private String extractSessionId(Event event) {
        if (event.getData() == null || event.getData().getObject() == null) {
            return null;
        }
        Matcher matcher = SESSION_ID_PATTERN.matcher(event.getData().getObject().toString());
        return matcher.find() ? matcher.group(1) : null;
    }

    private StripeClient stripeClient() {
        return new StripeClient(stripeConfig.getSecretKey());
    }
}
