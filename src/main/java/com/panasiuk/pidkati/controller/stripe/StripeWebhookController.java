package com.panasiuk.pidkati.controller.stripe;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.config.StripeConfig;
import com.panasiuk.pidkati.service.stripe.StripeWebhookService;
import com.panasiuk.pidkati.service.stripe.StripeWebhookSignatureVerifier;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/stripe/webhook")
@Slf4j
public class StripeWebhookController {

    private final StripeConfig stripeConfig;
    private final StripeWebhookService webhookService;
    private final StripeWebhookSignatureVerifier signatureVerifier;
    private final DeviceUtils deviceUtils;

    @PostMapping
    public ResponseEntity<String> handleWebhook(
        @RequestBody String payload,
        @RequestHeader("Stripe-Signature") String sigHeader,
        HttpServletRequest request
    ) {
        Event event;

        try {
            event = signatureVerifier.verify(payload, sigHeader, stripeConfig.getWebhookSecret());
            log.debug("Webhook signature verified successfully for event: {}", event.getType());
        } catch (SignatureVerificationException e) {
            log.error("SECURITY ALERT: Invalid webhook signature detected. Request rejected. Error: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid signature");
        } catch (Exception e) {
            log.error("Error processing webhook: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error processing webhook");
        }

        if (!ipAllowed(deviceUtils.getClientIpAddress(request))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Forbidden");
        }

        if (event.getId() == null || event.getId().isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid event");
        }

        try {
            webhookService.handleEvent(event);
            log.info("Successfully processed webhook event: {} (id: {})", event.getType(), event.getId());
            return ResponseEntity.ok("OK");
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid event");
        } catch (Exception e) {
            log.error("Error handling webhook event: {} (id: {})", event.getType(), event.getId(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error handling event");
        }
    }

    private boolean ipAllowed(String clientIp) {
        List<String> allowlist = stripeConfig.getWebhookIpAllowlist();
        if (allowlist == null || allowlist.isEmpty()) {
            return true;
        }
        boolean anyConfigured = false;
        for (String entry : allowlist) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            anyConfigured = true;
            if (entry.trim().equals(clientIp)) {
                return true;
            }
        }
        return !anyConfigured;
    }

}

