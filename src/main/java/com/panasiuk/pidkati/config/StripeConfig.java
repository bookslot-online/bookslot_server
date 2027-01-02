package com.panasiuk.pidkati.config;

import com.stripe.Stripe;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
@Getter
public class StripeConfig {

    @Value("${stripe.secret-key}")
    private String secretKey;

    @Value("${stripe.webhook-secret}")
    private String webhookSecret;

    /**
     * Optional Stripe webhook source IPs. Empty list = allow all (HMAC signature is still required).
     * Leftover ops: set {@code STRIPE_WEBHOOK_IP_ALLOWLIST} if you want a source-IP check; this is not
     * Stripe Connect and does not split shop vs SaaS keys.
     */
    @Value("${stripe.webhook-ip-allowlist:}")
    private List<String> webhookIpAllowlist = new ArrayList<>();

    @PostConstruct
    public void init() {
        Stripe.apiKey = secretKey;
    }

}

