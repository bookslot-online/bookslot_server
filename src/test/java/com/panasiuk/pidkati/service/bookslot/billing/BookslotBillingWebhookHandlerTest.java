package com.panasiuk.pidkati.service.bookslot.billing;

import com.panasiuk.pidkati.common.utils.StripeEventDeserializer;
import com.stripe.model.Event;
import com.stripe.model.Invoice;
import com.stripe.model.Subscription;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotBillingWebhookHandlerTest {

    @Mock private BookslotBillingService billingService;
    @Mock private StripeEventDeserializer eventDeserializer;
    @Mock private Event event;
    @Mock private Session session;
    @Mock private Invoice invoice;
    @Mock private Subscription stripeSubscription;

    private BookslotBillingWebhookHandler handler;

    @BeforeEach
    void setUp() {
        handler = new BookslotBillingWebhookHandler(billingService, eventDeserializer);
    }

    @Test
    void handles_subscriptionCheckoutSession_requiresPurpose() {
        when(event.getType()).thenReturn("checkout.session.completed");
        when(eventDeserializer.deserializeSession(event)).thenReturn(session);
        when(session.getMetadata()).thenReturn(Map.of());

        assertFalse(handler.handles(event));
    }

    @Test
    void handles_subscriptionCheckoutSession_withPurpose() {
        when(event.getType()).thenReturn("checkout.session.completed");
        when(eventDeserializer.deserializeSession(event)).thenReturn(session);
        when(session.getMetadata()).thenReturn(Map.of("purpose", "bookslot_billing"));

        assertTrue(handler.handles(event));
    }

    @Test
    void handles_checkoutWithBookslotPurposeEvenIfModeMissing() {
        when(event.getType()).thenReturn("checkout.session.completed");
        when(eventDeserializer.deserializeSession(event)).thenReturn(session);
        when(session.getMetadata()).thenReturn(Map.of("purpose", "bookslot_billing", "workspaceId", "ws_1"));

        assertTrue(handler.handles(event));
    }

    @Test
    void doesNotHandle_shopPaymentWithBookingId() {
        when(event.getType()).thenReturn("checkout.session.completed");
        when(eventDeserializer.deserializeSession(event)).thenReturn(session);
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

    @Test
    void handle_invoicePaid_throwsWhenDeserializeFails() {
        when(event.getType()).thenReturn("invoice.paid");
        when(event.getId()).thenReturn("evt_invoice");
        when(eventDeserializer.deserializeInvoice(event)).thenReturn(null);

        assertThrows(IllegalStateException.class, () -> handler.handle(event));
        verify(billingService, never()).applyFromStripe(any(), any(), any(), any(), any(), any());
    }

    @Test
    void handle_invoiceWithoutSubscriptionOrMetadata_doesNotApply() {
        when(event.getType()).thenReturn("invoice.paid");
        when(eventDeserializer.deserializeInvoice(event)).thenReturn(invoice);
        when(invoice.getMetadata()).thenReturn(Map.of());
        when(invoice.getParent()).thenReturn(null);

        handler.handle(event);

        verify(billingService, never()).applyFromStripe(any(), any(), any(), any(), any(), any());
    }

    @Test
    void handle_checkoutWithoutPurpose_doesNotApply() {
        when(event.getType()).thenReturn("checkout.session.completed");
        when(eventDeserializer.deserializeSession(event)).thenReturn(session);
        when(session.getMetadata()).thenReturn(Map.of("workspaceId", "ws_victim"));

        handler.handle(event);

        verify(billingService, never()).applyFromStripe(any(), any(), any(), any(), any(), any());
    }

    @Test
    void handle_subscriptionWithoutPurpose_doesNotApply() {
        when(event.getType()).thenReturn("customer.subscription.updated");
        when(eventDeserializer.deserializeSubscription(event)).thenReturn(stripeSubscription);
        when(stripeSubscription.getMetadata()).thenReturn(Map.of("workspaceId", "ws_victim"));

        handler.handle(event);

        verify(billingService, never()).applyFromStripe(any(), any(), any(), any(), any(), any());
    }

    @Test
    void handle_invoiceWithoutPurpose_doesNotApplyEvenWithSubscriptionId() {
        when(event.getType()).thenReturn("invoice.paid");
        when(eventDeserializer.deserializeInvoice(event)).thenReturn(invoice);
        when(invoice.getMetadata()).thenReturn(Map.of());
        Invoice.Parent parent = org.mockito.Mockito.mock(Invoice.Parent.class);
        Invoice.Parent.SubscriptionDetails details =
                org.mockito.Mockito.mock(Invoice.Parent.SubscriptionDetails.class);
        when(invoice.getParent()).thenReturn(parent);
        when(parent.getSubscriptionDetails()).thenReturn(details);
        when(details.getMetadata()).thenReturn(Map.of());

        handler.handle(event);

        verify(billingService, never()).applyFromStripe(any(), any(), any(), any(), any(), any());
    }

    @Test
    void handle_checkoutWithPurpose_appliesWithoutPassingMetadataWorkspaceId() {
        when(event.getType()).thenReturn("checkout.session.completed");
        when(eventDeserializer.deserializeSession(event)).thenReturn(session);
        when(session.getMetadata()).thenReturn(Map.of(
                "purpose", "bookslot_billing",
                "workspaceId", "ws_victim"));
        when(session.getCustomer()).thenReturn("cus_owner");
        when(session.getSubscription()).thenReturn("sub_owner");

        handler.handle(event);

        verify(billingService).applyFromStripe(
                null,
                BookslotBillingStatus.ACTIVE,
                null,
                null,
                "cus_owner",
                "sub_owner");
    }
}
