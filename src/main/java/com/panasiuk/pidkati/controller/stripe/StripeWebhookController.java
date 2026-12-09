package com.panasiuk.pidkati.controller.stripe;

import com.panasiuk.pidkati.config.StripeConfig;
import com.panasiuk.pidkati.service.stripe.StripeWebhookService;
import com.panasiuk.pidkati.service.stripe.StripeWebhookSignatureVerifier;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/stripe/webhook")
@Slf4j
public class StripeWebhookController {

    private final StripeConfig stripeConfig;
    private final StripeWebhookService webhookService;
    private final StripeWebhookSignatureVerifier signatureVerifier;

    @PostMapping
    public ResponseEntity<String> handleWebhook(
        @RequestBody String payload,
        @RequestHeader("Stripe-Signature") String sigHeader
    ) {
        Event event;

        try {
            // CRITICAL SECURITY: Verify that the request is actually from Stripe
            // This uses HMAC-SHA256 signature verification with the webhook secret
            // If signature doesn't match, SignatureVerificationException is thrown
            event = signatureVerifier.verify(payload, sigHeader, stripeConfig.getWebhookSecret());
            log.debug("Webhook signature verified successfully for event: {}", event.getType());
        } catch (SignatureVerificationException e) {
            // This means someone tried to send a fake webhook or signature is invalid
            log.error("SECURITY ALERT: Invalid webhook signature detected. Request rejected. Error: {}", e.getMessage());
            log.error("This could be an attack attempt or misconfigured webhook endpoint");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid signature");
        } catch (Exception e) {
            log.error("Error processing webhook: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error processing webhook");
        }

        try {
            webhookService.handleEvent(event);
            log.info("Successfully processed webhook event: {} (id: {})", event.getType(), event.getId());
            return ResponseEntity.ok("OK");
        } catch (Exception e) {
            log.error("Error handling webhook event: {} (id: {})", event.getType(), event.getId(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error handling event");
        }
    }

}

