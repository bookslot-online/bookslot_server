package com.panasiuk.pidkati.common.utils;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled task for refreshing currency exchange rates.
 * <p>
 * This component periodically refreshes exchange rates from Stripe's FX Quotes API
 * to ensure the cache stays fresh and users always get up-to-date rates.
 * </p>
 * 
 * @author Denys Panasiuk
 * @since 1.0
 */
@Component
@Slf4j
public class CurrencyRateRefreshScheduler {

    private final CurrencyConverter currencyConverter;

    public CurrencyRateRefreshScheduler(CurrencyConverter currencyConverter) {
        this.currencyConverter = currencyConverter;
    }

    /**
     * Refreshes exchange rates every hour.
     * Runs at the top of every hour (e.g., 1:00, 2:00, 3:00).
     * 
     * Cron expression: "0 0 * * * ?"
     * - 0 seconds
     * - 0 minutes
     * - Every hour
     * - Every day
     * - Every month
     * - Any day of week
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void refreshRates() {
        log.info("Starting scheduled currency rate refresh...");
        try {
            currencyConverter.preloadRates();
            log.info("Currency rate refresh completed successfully");
        } catch (Exception e) {
            log.error("Failed to refresh currency rates: {}", e.getMessage(), e);
        }
    }
}
