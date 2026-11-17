package com.panasiuk.pidkati.common.utils;

import com.panasiuk.pidkati.config.StripeConfig;
import com.stripe.StripeClient;
import com.stripe.model.Event;
import com.stripe.model.Invoice;
import com.stripe.model.Subscription;
import com.stripe.model.checkout.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility class for deserializing Stripe event objects.
 * <p>
 * This class provides methods to safely extract Stripe objects (Session, Subscription, Invoice)
 * from Stripe webhook events, with fallback mechanisms when standard deserialization fails.
 * </p>
 * 
 * <p>
 * The class uses pattern matching to extract object IDs from event data when direct
 * deserialization is not possible, then retrieves the objects directly from the Stripe API.
 * </p>
 * 
 * @author Denys Panasiuk
 * @since 1.0
 */
@Component
@RequiredArgsConstructor
@Slf4j
@SuppressWarnings("deprecation")
public class StripeEventDeserializer {

    private final StripeConfig stripeConfig;

    /**
     * Creates a StripeClient instance using the configured secret key.
     * 
     * @return a new StripeClient instance
     */
    private StripeClient getStripeClient() {
        return new StripeClient(stripeConfig.getSecretKey());
    }

    /**
     * Pattern for matching Stripe checkout session IDs (e.g., cs_test_... or cs_live_...).
     */
    private static final Pattern SESSION_ID_PATTERN = Pattern.compile("(cs_[a-zA-Z0-9_]+)");

    /**
     * Pattern for matching Stripe subscription IDs (e.g., sub_...).
     */
    private static final Pattern SUBSCRIPTION_ID_PATTERN = Pattern.compile("(sub_[a-zA-Z0-9_]+)");

    /**
     * Pattern for matching Stripe invoice IDs (e.g., in_...).
     */
    private static final Pattern INVOICE_ID_PATTERN = Pattern.compile("(in_[a-zA-Z0-9_]+)");

    /**
     * Attempts to deserialize a Session object from a Stripe event.
     * 
     * <p>
     * First tries to deserialize the Session directly from the event data.
     * If that fails, attempts to extract the session ID from the event data
     * using pattern matching, then retrieves the Session directly from the Stripe API.
     * </p>
     * 
     * @param event the Stripe webhook event, must not be null
     * @return the Session object, or null if it cannot be determined
     */
    public Session deserializeSession(Event event) {
        if (event == null) {
            throw new IllegalArgumentException("Event cannot be null");
        }

        // Try standard deserialization first
        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (dataObj instanceof Session) {
                return (Session) dataObj;
            }
        } catch (Exception e) {
            log.debug("Failed to deserialize Session from event, trying alternative method", e);
        }

        // Fallback: extract session ID and retrieve from API
        String sessionId = extractSessionId(event);
        if (sessionId != null) {
            try {
                Session session = getStripeClient().checkout().sessions().retrieve(sessionId);
                log.info("Retrieved Session {} directly from Stripe API", sessionId);
                return session;
            } catch (Exception e) {
                log.error("Failed to retrieve Session {} from Stripe API", sessionId, e);
            }
        }

        log.error("Could not determine session ID from event");
        return null;
    }

    /**
     * Attempts to deserialize a Subscription object from a Stripe event.
     * 
     * <p>
     * First tries to deserialize the Subscription directly from the event data.
     * If that fails, attempts to extract the subscription ID from the event data
     * using pattern matching, then retrieves the Subscription directly from the Stripe API.
     * </p>
     * 
     * @param event the Stripe webhook event, must not be null
     * @return the Subscription object, or null if it cannot be determined
     */
    public Subscription deserializeSubscription(Event event) {
        if (event == null) {
            throw new IllegalArgumentException("Event cannot be null");
        }

        // Try standard deserialization first
        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (dataObj instanceof Subscription) {
                return (Subscription) dataObj;
            }
        } catch (Exception e) {
            log.debug("Failed to deserialize Subscription from event, trying alternative method", e);
        }

        // Fallback: extract subscription ID and retrieve from API
        String subscriptionId = extractSubscriptionId(event);
        if (subscriptionId != null) {
            try {
                Subscription subscription = getStripeClient().subscriptions().retrieve(subscriptionId);
                log.info("Retrieved Subscription {} directly from Stripe API", subscriptionId);
                return subscription;
            } catch (Exception e) {
                log.error("Failed to retrieve Subscription {} from Stripe API", subscriptionId, e);
            }
        }

        log.error("Could not determine subscription ID from event");
        return null;
    }

    /**
     * Attempts to deserialize an Invoice object from a Stripe event.
     * 
     * <p>
     * First tries to deserialize the Invoice directly from the event data.
     * If that fails, attempts to extract the invoice ID from the event data
     * using pattern matching, then retrieves the Invoice directly from the Stripe API.
     * </p>
     * 
     * @param event the Stripe webhook event, must not be null
     * @return the Invoice object, or null if it cannot be determined
     */
    public Invoice deserializeInvoice(Event event) {
        if (event == null) {
            throw new IllegalArgumentException("Event cannot be null");
        }

        // Try standard deserialization first
        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (dataObj instanceof Invoice) {
                return (Invoice) dataObj;
            }
        } catch (Exception e) {
            log.debug("Failed to deserialize Invoice from event, trying alternative method", e);
        }

        // Fallback: extract invoice ID and retrieve from API
        String invoiceId = extractInvoiceId(event);
        if (invoiceId != null) {
            try {
                Invoice invoice = getStripeClient().invoices().retrieve(invoiceId);
                log.info("Retrieved Invoice {} directly from Stripe API", invoiceId);
                return invoice;
            } catch (Exception e) {
                log.error("Failed to retrieve Invoice {} from Stripe API", invoiceId, e);
            }
        }

        log.error("Could not determine invoice ID from event");
        return null;
    }

    /**
     * Extracts a checkout session ID from the event data using pattern matching.
     * 
     * @param event the Stripe webhook event, must not be null
     * @return the session ID if found, null otherwise
     */
    private String extractSessionId(Event event) {
        if (event.getData() == null) {
            return null;
        }

        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (dataObj == null) {
                return null;
            }
            String dataStr = dataObj.toString();
            Matcher matcher = SESSION_ID_PATTERN.matcher(dataStr);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (Exception e) {
            log.debug("Could not extract session ID from event data", e);
        }

        return null;
    }

    /**
     * Extracts a subscription ID from the event data using pattern matching.
     * 
     * @param event the Stripe webhook event, must not be null
     * @return the subscription ID if found, null otherwise
     */
    private String extractSubscriptionId(Event event) {
        if (event.getData() == null) {
            return null;
        }

        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (dataObj == null) {
                return null;
            }
            String dataStr = dataObj.toString();
            Matcher matcher = SUBSCRIPTION_ID_PATTERN.matcher(dataStr);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (Exception e) {
            log.debug("Could not extract subscription ID from event data", e);
        }

        return null;
    }

    /**
     * Extracts an invoice ID from the event data using pattern matching.
     * 
     * @param event the Stripe webhook event, must not be null
     * @return the invoice ID if found, null otherwise
     */
    private String extractInvoiceId(Event event) {
        if (event.getData() == null) {
            return null;
        }

        try {
            Object dataObj = event.getDataObjectDeserializer().getObject().orElse(null);
            if (dataObj == null) {
                return null;
            }
            String dataStr = dataObj.toString();
            Matcher matcher = INVOICE_ID_PATTERN.matcher(dataStr);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (Exception e) {
            log.debug("Could not extract invoice ID from event data", e);
        }

        return null;
    }
}

