package com.panasiuk.pidkati.service.bookslot.billing;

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
        try {
            switch (type) {
                case "checkout.session.completed" -> handleCheckoutCompleted(event);
                case "customer.subscription.updated" -> handleSubscription(event, false);
                case "customer.subscription.deleted" -> handleSubscription(event, true);
                case "invoice.paid" -> handleInvoice(event, BookslotBillingStatus.ACTIVE);
                case "invoice.payment_failed" -> handleInvoice(event, BookslotBillingStatus.PAST_DUE);
                default -> log.debug("Ignoring non-billing Stripe event {}", event.getType());
            }
        } catch (Exception e) {
            log.error("Failed to apply Bookslot billing from Stripe event {}", event.getId(), e);
        }
    }

    private boolean handlesCheckout(Event event) {
        Session session = deserialize(event, Session.class);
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
        Session session = deserialize(event, Session.class);
        if (session == null) {
            return;
        }
        Map<String, String> metadata = metadata(session.getMetadata());
        billingService.applyFromStripe(
                metadata.get("workspaceId"),
                BookslotBillingStatus.ACTIVE,
                null,
                false,
                session.getCustomer(),
                session.getSubscription());
    }

    private void handleSubscription(Event event, boolean deleted) {
        Subscription subscription = deserialize(event, Subscription.class);
        if (subscription == null) {
            return;
        }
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
        Invoice invoice = deserialize(event, Invoice.class);
        if (invoice == null) {
            return;
        }
        Map<String, String> metadata = metadata(invoice.getMetadata());
        if (metadata.get("workspaceId") == null && invoice.getParent() != null
                && invoice.getParent().getSubscriptionDetails() != null) {
            metadata = metadata(invoice.getParent().getSubscriptionDetails().getMetadata());
        }
        billingService.applyFromStripe(
                metadata.get("workspaceId"),
                status,
                null,
                false,
                invoice.getCustomer(),
                invoiceSubscriptionId(invoice));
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

    private static Map<String, String> metadata(Map<String, String> metadata) {
        return metadata != null ? metadata : Map.of();
    }

    private static <T> T deserialize(Event event, Class<T> type) {
        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (type.isInstance(dataObj)) {
                return type.cast(dataObj);
            }
        } catch (Exception e) {
            log.warn("Failed to deserialize {} from Stripe event {}", type.getSimpleName(), event.getId(), e);
        }
        return null;
    }
}
