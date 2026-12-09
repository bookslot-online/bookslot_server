package com.panasiuk.pidkati.controller.stripe;

import com.panasiuk.pidkati.config.StripeConfig;
import com.panasiuk.pidkati.service.stripe.StripeWebhookService;
import com.panasiuk.pidkati.service.stripe.StripeWebhookSignatureVerifier;
import com.stripe.model.Event;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StripeWebhookControllerTest {

    private static final String WEBHOOK_SECRET = "whsec_test_unit_secret";
    private static final String PAYLOAD = "{"
            + "\"id\":\"evt_test_1\","
            + "\"object\":\"event\","
            + "\"api_version\":\"2024-11-20.acacia\","
            + "\"created\":1733760000,"
            + "\"type\":\"checkout.session.completed\","
            + "\"data\":{\"object\":{\"id\":\"cs_test\",\"object\":\"checkout.session\"}},"
            + "\"livemode\":false,"
            + "\"pending_webhooks\":1,"
            + "\"request\":{\"id\":null,\"idempotency_key\":null}"
            + "}";

    @Mock
    private StripeConfig stripeConfig;
    @Mock
    private StripeWebhookService webhookService;

    private StripeWebhookController controller;

    @BeforeEach
    void setUp() {
        when(stripeConfig.getWebhookSecret()).thenReturn(WEBHOOK_SECRET);
        controller = new StripeWebhookController(
                stripeConfig, webhookService, new StripeWebhookSignatureVerifier());
    }

    @Test
    void validSignature_callsHandleEventAndReturns200() {
        ResponseEntity<String> response = controller.handleWebhook(
                PAYLOAD, stripeSignature(PAYLOAD, WEBHOOK_SECRET));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("OK", response.getBody());
        verify(webhookService).handleEvent(any(Event.class));
    }

    @Test
    void tamperedPayload_returns400AndDoesNotHandleEvent() {
        String signature = stripeSignature(PAYLOAD, WEBHOOK_SECRET);

        ResponseEntity<String> response = controller.handleWebhook(
                PAYLOAD.replace("evt_test_1", "evt_tampered"), signature);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Invalid signature", response.getBody());
        verify(webhookService, never()).handleEvent(any());
    }

    @Test
    void wrongSecret_returns400AndDoesNotHandleEvent() {
        ResponseEntity<String> response = controller.handleWebhook(
                PAYLOAD, stripeSignature(PAYLOAD, "whsec_wrong_secret"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Invalid signature", response.getBody());
        verify(webhookService, never()).handleEvent(any());
    }

    private static String stripeSignature(String payload, String secret) {
        long timestamp = Instant.now().getEpochSecond();
        String signedPayload = timestamp + "." + payload;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(signedPayload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return "t=" + timestamp + ",v1=" + hex;
        } catch (Exception e) {
            throw new IllegalStateException("Unable to build Stripe-shaped test signature", e);
        }
    }
}
