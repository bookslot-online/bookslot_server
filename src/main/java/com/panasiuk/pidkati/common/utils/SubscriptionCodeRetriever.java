package com.panasiuk.pidkati.common.utils;

import org.springframework.stereotype.Component;

/**
 * Legacy hook for session limits — SushiBoss has no paid subscription tiers.
 */
@Component
public class SubscriptionCodeRetriever {

    public String getUserSubscriptionCode(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("User ID cannot be null or empty");
        }
        return null;
    }
}
