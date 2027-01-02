package com.panasiuk.pidkati.service.stripe.impl;

import com.panasiuk.pidkati.config.StripeConfig;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingWebhookHandler;
import com.panasiuk.pidkati.service.shop.BookingService;
import com.panasiuk.pidkati.service.shop.ShopOrderService;
import com.panasiuk.pidkati.service.stripe.StripeEventIdempotencyService;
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

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShopStripeWebhookServiceImplTest {

    @Mock private StripeConfig stripeConfig;
    @Mock private ShopOrderService shopOrderService;
    @Mock private BookingService bookingService;
    @Mock private StripeEventIdempotencyService eventIdempotencyService;
    @Mock private BookslotBillingWebhookHandler billingWebhookHandler;
    @Mock private Event event;
    @Mock private EventDataObjectDeserializer deserializer;
    @Mock private Session session;
    @Mock private com.stripe.model.Refund refund;

    private ShopStripeWebhookServiceImpl webhookService;

    @BeforeEach
    void setUp() {
        webhookService = new ShopStripeWebhookServiceImpl(
                stripeConfig, shopOrderService, bookingService, eventIdempotencyService, billingWebhookHandler);
        lenient().when(billingWebhookHandler.handles(any())).thenReturn(false);
    }

    @Test
    void checkoutSessionCompleted_marksBookingPaid() {
        stubEvent("evt_1", "checkout.session.completed", session);
        when(eventIdempotencyService.tryAcquire("evt_1", "checkout.session.completed")).thenReturn(true);
        when(session.getMode()).thenReturn("payment");
        when(session.getMetadata()).thenReturn(Map.of("bookingId", "b-1"));
        when(session.getId()).thenReturn("cs_1");
        when(session.getPaymentIntent()).thenReturn("pi_1");

        webhookService.handleEvent(event);

        verify(bookingService).markPaid("b-1", "cs_1", "pi_1");
    }

    @Test
    void duplicateEventIsIdempotent_doesNotMarkPaidAgain() {
        when(event.getId()).thenReturn("evt_1");
        when(event.getType()).thenReturn("checkout.session.completed");
        when(eventIdempotencyService.tryAcquire("evt_1", "checkout.session.completed")).thenReturn(false);

        webhookService.handleEvent(event);

        verify(bookingService, never()).markPaid(any(), any(), any());
    }

    @Test
    void checkoutSessionCompleted_withoutBookingMetadata_isGracefullyIgnored() {
        stubEvent("evt_1", "checkout.session.completed", session);
        when(eventIdempotencyService.tryAcquire("evt_1", "checkout.session.completed")).thenReturn(true);
        when(session.getMode()).thenReturn("payment");
        when(session.getMetadata()).thenReturn(Map.of());
        when(session.getId()).thenReturn("cs_1");

        webhookService.handleEvent(event);

        verify(bookingService, never()).markPaid(any(), any(), any());
    }

    @Test
    void checkoutSessionCompleted_fallsBackToShopOrderIdMetadataForLegacyOrders() {
        stubEvent("evt_1", "checkout.session.completed", session);
        when(eventIdempotencyService.tryAcquire("evt_1", "checkout.session.completed")).thenReturn(true);
        when(session.getMode()).thenReturn("payment");
        when(session.getMetadata()).thenReturn(Map.of("shopOrderId", "legacy-1"));
        when(session.getId()).thenReturn("cs_1");
        when(session.getPaymentIntent()).thenReturn("pi_1");

        webhookService.handleEvent(event);

        verify(bookingService).markPaid(eq("legacy-1"), eq("cs_1"), eq("pi_1"));
    }

    @Test
    void checkoutSessionExpired_marksBookingExpired() {
        stubEvent("evt_1", "checkout.session.expired", session);
        when(eventIdempotencyService.tryAcquire("evt_1", "checkout.session.expired")).thenReturn(true);
        when(session.getMetadata()).thenReturn(Map.of("bookingId", "b-2"));
        when(session.getId()).thenReturn("cs_2");

        webhookService.handleEvent(event);

        verify(bookingService).markExpired("b-2");
    }

    @Test
    void billingHandlerClaim_doesNotRunShopSwitch() {
        when(event.getId()).thenReturn("evt_1");
        when(event.getType()).thenReturn("checkout.session.completed");
        when(billingWebhookHandler.handles(event)).thenReturn(true);
        when(eventIdempotencyService.tryAcquire("evt_1", "checkout.session.completed")).thenReturn(true);

        webhookService.handleEvent(event);

        var order = inOrder(eventIdempotencyService, billingWebhookHandler);
        order.verify(eventIdempotencyService).tryAcquire("evt_1", "checkout.session.completed");
        order.verify(billingWebhookHandler).handle(event);
        verify(bookingService, never()).markPaid(any(), any(), any());
    }

    @Test
    void billingDuplicate_doesNotHandle() {
        when(event.getId()).thenReturn("evt_1");
        when(event.getType()).thenReturn("invoice.paid");
        when(eventIdempotencyService.tryAcquire("evt_1", "invoice.paid")).thenReturn(false);

        webhookService.handleEvent(event);

        verify(billingWebhookHandler, never()).handle(any());
        verify(bookingService, never()).markPaid(any(), any(), any());
    }

    @Test
    void billingHandleSuccess_acquiresBeforeHandle() {
        when(event.getId()).thenReturn("evt_1");
        when(event.getType()).thenReturn("invoice.paid");
        when(billingWebhookHandler.handles(event)).thenReturn(true);
        when(eventIdempotencyService.tryAcquire("evt_1", "invoice.paid")).thenReturn(true);

        webhookService.handleEvent(event);

        var order = inOrder(eventIdempotencyService, billingWebhookHandler);
        order.verify(eventIdempotencyService).tryAcquire("evt_1", "invoice.paid");
        order.verify(billingWebhookHandler).handle(event);
    }

    @Test
    void blankEventId_doesNotHandleBillingOrShop() {
        when(event.getId()).thenReturn(" ");
        when(event.getType()).thenReturn("invoice.paid");

        assertThrows(IllegalArgumentException.class, () -> webhookService.handleEvent(event));

        verify(billingWebhookHandler, never()).handle(any());
        verify(bookingService, never()).markPaid(any(), any(), any());
    }

    @Test
    void unknownEventTypeIsIgnored() {
        when(event.getId()).thenReturn("evt_1");
        when(event.getType()).thenReturn("invoice.paid");
        when(eventIdempotencyService.tryAcquire("evt_1", "invoice.paid")).thenReturn(true);

        webhookService.handleEvent(event);

        verify(bookingService, never()).markPaid(any(), any(), any());
        verify(bookingService, never()).markExpired(any());
    }

    @Test
    void refundCreated_recordsRefundOnShopOrder() {
        stubRefundEvent("evt_r1", refund);
        when(eventIdempotencyService.tryAcquire("evt_r1", "refund.created")).thenReturn(true);
        when(refund.getMetadata()).thenReturn(Map.of("shopOrderId", "o-9"));
        when(refund.getId()).thenReturn("re_9");
        when(refund.getAmount()).thenReturn(100L);

        webhookService.handleEvent(event);

        verify(shopOrderService).applyRecordedStripeRefund("o-9", "re_9", 100L);
    }

    private void stubEvent(String id, String type, Session dataObject) {
        when(event.getId()).thenReturn(id);
        when(event.getType()).thenReturn(type);
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);
        when(deserializer.getObject()).thenReturn(Optional.of(dataObject));
    }

    private void stubRefundEvent(String id, com.stripe.model.Refund dataObject) {
        when(event.getId()).thenReturn(id);
        when(event.getType()).thenReturn("refund.created");
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);
        when(deserializer.getObject()).thenReturn(Optional.of(dataObject));
    }
}
