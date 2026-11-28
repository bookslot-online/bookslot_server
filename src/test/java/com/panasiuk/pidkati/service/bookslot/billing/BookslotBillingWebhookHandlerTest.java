package com.panasiuk.pidkati.service.bookslot.billing;

import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotBillingWebhookHandlerTest {

    @Mock private BookslotBillingService billingService;
    @Mock private Event event;
    @Mock private EventDataObjectDeserializer deserializer;
    @Mock private Session session;

    private BookslotBillingWebhookHandler handler;

    @BeforeEach
    void setUp() {
        handler = new BookslotBillingWebhookHandler(billingService);
    }

    @Test
    void handles_subscriptionCheckoutSession() {
        stubEvent("checkout.session.completed", session);
        when(session.getMode()).thenReturn("subscription");

        assertTrue(handler.handles(event));
    }

    @Test
    void handles_checkoutWithBookslotPurposeEvenIfModeMissing() {
        stubEvent("checkout.session.completed", session);
        when(session.getMode()).thenReturn(null);
        when(session.getMetadata()).thenReturn(Map.of("purpose", "bookslot_billing", "workspaceId", "ws_1"));

        assertTrue(handler.handles(event));
    }

    @Test
    void doesNotHandle_shopPaymentWithBookingId() {
        stubEvent("checkout.session.completed", session);
        when(session.getMode()).thenReturn("payment");
        when(session.getMetadata()).thenReturn(Map.of("bookingId", "b-1"));

        assertFalse(handler.handles(event));
    }

    @Test
    void handles_invoiceAndSubscriptionTypes_notShopRefund() {
        when(event.getType()).thenReturn(
                "invoice.paid",
                "invoice.payment_failed",
                "customer.subscription.updated",
                "customer.subscription.deleted",
                "refund.created");

        assertTrue(handler.handles(event));
        assertTrue(handler.handles(event));
        assertTrue(handler.handles(event));
        assertTrue(handler.handles(event));
        assertFalse(handler.handles(event));
    }

    private void stubEvent(String type, Session dataObject) {
        when(event.getType()).thenReturn(type);
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);
        when(deserializer.getObject()).thenReturn(Optional.of(dataObject));
    }
}
