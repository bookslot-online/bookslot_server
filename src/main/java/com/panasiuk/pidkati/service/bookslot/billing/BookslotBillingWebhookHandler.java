package com.panasiuk.pidkati.service.bookslot.billing;

import com.panasiuk.pidkati.common.utils.StripeEventDeserializer;
import com.stripe.model.Event;
import com.stripe.model.Invoice;
import com.stripe.model.Subscription;
import com.stripe.model.SubscriptionItem;
import com.stripe.model.checkout.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookslotBillingWebhookHandler {

    private final BookslotBillingService billingService;
    private final StripeEventDeserializer eventDeserializer;

    public boolean handles(Event event) {
        if (event == null) {
            return false;
        }
        String type = event.getType();
        if (type == null) {
            return false;
        }
        return switch (type) {
            case "customer.subscription.updated",
                 "customer.subscription.deleted",
                 "invoice.paid",
                 "invoice.payment_failed" -> true;
            case "checkout.session.completed" -> handlesCheckout(event);
            default -> false;
        };
    }

    public void handle(Event event) {
        if (event == null) {
            return;
        }
        String type = event.getType();
        if (type == null) {
            return;
        }
        switch (type) {
            case "checkout.session.completed" -> handleCheckoutCompleted(event);
            case "customer.subscription.updated" -> handleSubscription(event, false);
            case "customer.subscription.deleted" -> handleSubscription(event, true);
            case "invoice.paid" -> handleInvoice(event, BookslotBillingStatus.ACTIVE);
            case "invoice.payment_failed" -> handleInvoice(event, BookslotBillingStatus.PAST_DUE);
            default -> log.debug("Ignoring non-billing Stripe event {}", event.getType());
        }
    }

    private boolean handlesCheckout(Event event) {
        Session session = eventDeserializer.deserializeSession(event);
        if (session == null) {
            return false;
        }
        if ("subscription".equals(session.getMode())) {
            return true;
        }
        Map<String, String> metadata = metadata(session.getMetadata());
        return "bookslot_billing".equals(metadata.get("purpose"));
    }

    private void handleCheckoutCompleted(Event event) {
        Session session = requireDeserialized(eventDeserializer.deserializeSession(event), "Session", event);
        Map<String, String> metadata = metadata(session.getMetadata());
        billingService.applyFromStripe(
                metadata.get("workspaceId"),
                BookslotBillingStatus.ACTIVE,
                null,
                null,
                session.getCustomer(),
                session.getSubscription());
    }

    private void handleSubscription(Event event, boolean deleted) {
        Subscription subscription = requireDeserialized(
                eventDeserializer.deserializeSubscription(event), "Subscription", event);
        Map<String, String> metadata = metadata(subscription.getMetadata());
        BookslotBillingStatus status = deleted
                ? BookslotBillingStatus.CANCELED
                : mapStripeSubscriptionStatus(subscription.getStatus());
        if (status == null) {
            return;
        }
        billingService.applyFromStripe(
                metadata.get("workspaceId"),
                status,
                currentPeriodEnd(subscription),
                Boolean.TRUE.equals(subscription.getCancelAtPeriodEnd()),
                subscription.getCustomer(),
                subscription.getId());
    }

    private void handleInvoice(Event event, BookslotBillingStatus status) {
        Invoice invoice = requireDeserialized(eventDeserializer.deserializeInvoice(event), "Invoice", event);
        Map<String, String> metadata = metadata(invoice.getMetadata());
        if (metadata.get("workspaceId") == null && invoice.getParent() != null
                && invoice.getParent().getSubscriptionDetails() != null) {
            metadata = metadata(invoice.getParent().getSubscriptionDetails().getMetadata());
        }
        String subscriptionId = invoiceSubscriptionId(invoice);
        if (!isBookslotInvoice(metadata, subscriptionId)) {
            return;
        }
        billingService.applyFromStripe(
                metadata.get("workspaceId"),
                status,
                null,
                null,
                invoice.getCustomer(),
                subscriptionId);
    }

    static BookslotBillingStatus mapStripeSubscriptionStatus(String stripeStatus) {
        if (stripeStatus == null) {
            return null;
        }
        return switch (stripeStatus) {
            case "active" -> BookslotBillingStatus.ACTIVE;
            case "past_due" -> BookslotBillingStatus.PAST_DUE;
            case "canceled" -> BookslotBillingStatus.CANCELED;
            case "unpaid" -> BookslotBillingStatus.UNPAID;
            default -> null;
        };
    }

    private static Instant currentPeriodEnd(Subscription subscription) {
        if (subscription.getItems() == null || subscription.getItems().getData() == null) {
            return null;
        }
        List<SubscriptionItem> items = subscription.getItems().getData();
        if (items.isEmpty() || items.get(0).getCurrentPeriodEnd() == null) {
            return null;
        }
        return Instant.ofEpochSecond(items.get(0).getCurrentPeriodEnd());
    }

    private static String invoiceSubscriptionId(Invoice invoice) {
        if (invoice.getParent() == null || invoice.getParent().getSubscriptionDetails() == null) {
            return null;
        }
        return invoice.getParent().getSubscriptionDetails().getSubscription();
    }

    private static boolean isBookslotInvoice(Map<String, String> metadata, String subscriptionId) {
        if (subscriptionId != null && !subscriptionId.isBlank()) {
            return true;
        }
        if (metadata.get("workspaceId") != null && !metadata.get("workspaceId").isBlank()) {
            return true;
        }
        return "bookslot_billing".equals(metadata.get("purpose"));
    }

    private static Map<String, String> metadata(Map<String, String> metadata) {
        return metadata != null ? metadata : Map.of();
    }

    private static <T> T requireDeserialized(T object, String typeName, Event event) {
        if (object == null) {
            throw new IllegalStateException(
                    "Failed to deserialize " + typeName + " from Stripe event " + event.getId());
        }
        return object;
    }
}
