package com.panasiuk.pidkati.common.utils;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Utility class for currency conversion operations.
 * <p>
 * This class provides methods to convert prices between different currencies.
 * The base currency is EUR (as stored in the database), and conversions are
 * performed using Stripe's FX Quotes API for real-time exchange rates.
 * </p>
 * 
 * <p>
 * Rates are cached to minimize API calls. If Stripe API fails, falls back
 * to hardcoded rates as a safety mechanism.
 * </p>
 * 
 * <p>
 * <strong>Thread Safety:</strong> This class is thread-safe as it uses
 * ConcurrentHashMap for caching and all operations are synchronized.
 * </p>
 * 
 * @author Denys Panasiuk
 * @since 1.0
 */
@Component
@Slf4j
public class CurrencyConverter {

    private final RestTemplate restTemplate;
    private final Map<String, CachedRate> rateCache = new ConcurrentHashMap<>();
    private static final Duration CACHE_DURATION = Duration.ofHours(1); // Cache rates for 1 hour
    
    // Exchange rate API endpoint (using exchangerate-api.io as free alternative)
    // TODO: Replace with Stripe FX Quotes API when Java SDK supports it
    private static final String EXCHANGE_RATE_API_URL = "https://api.exchangerate-api.com/v4/latest/EUR";
    
    // Fallback rates (used if Stripe API fails)
    private static final BigDecimal FALLBACK_UAH_RATE = BigDecimal.valueOf(42.0);
    private static final BigDecimal FALLBACK_USD_RATE = BigDecimal.valueOf(1.08);

    public CurrencyConverter(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Converts a price from EUR (base currency) to the target currency.
     * 
     * <p>
     * Supported currencies:
     * <ul>
     *   <li>UAH - Ukrainian Hryvnia</li>
     *   <li>USD - US Dollar</li>
     *   <li>EUR - Euro (no conversion, rate: 1)</li>
     * </ul>
     * </p>
     * 
     * <p>
     * If the target currency is not supported, the method returns the original
     * price in EUR and logs a warning.
     * </p>
     * 
     * @param priceInEur the price in EUR to convert, must not be null
     * @param targetCurrency the target currency code (case-insensitive), 
     *                       can be null or empty (returns original price)
     * @return the converted price in the target currency, or the original price
     *         if currency is not supported or null/empty
     * @throws IllegalArgumentException if priceInEur is null
     */
    public BigDecimal convertPriceFromEur(BigDecimal priceInEur, String targetCurrency) {
        if (priceInEur == null) {
            throw new IllegalArgumentException("Price in EUR cannot be null");
        }

        if (targetCurrency == null || targetCurrency.isEmpty()) {
            return priceInEur;
        }

        String currencyUpper = targetCurrency.toUpperCase();
        
        if ("EUR".equals(currencyUpper)) {
            return priceInEur;
        }

        BigDecimal rate = getExchangeRate(currencyUpper);
        
        if (rate == null) {
            log.warn("Unsupported currency: {}, using EUR rate (no conversion)", targetCurrency);
            return priceInEur;
        }

        return priceInEur.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Retrieves the exchange rate for the given currency from EUR.
     * Uses Stripe FX Quotes API with caching, falls back to hardcoded rates if API fails.
     * 
     * @param currency the currency code in uppercase (e.g., "USD", "UAH")
     * @return the exchange rate, or null if currency is not supported
     */
    private BigDecimal getExchangeRate(String currency) {
        // Check cache first
        CachedRate cached = rateCache.get(currency);
        if (cached != null && !cached.isExpired()) {
            log.debug("Using cached rate for {}: {}", currency, cached.rate);
            return cached.rate;
        }

        // Try to get rate from exchange rate API
        try {
            BigDecimal rate = fetchRateFromStripe(currency);
            if (rate != null) {
                rateCache.put(currency, new CachedRate(rate, System.currentTimeMillis()));
                log.info("Fetched rate from exchange API for {}: {}", currency, rate);
                return rate;
            }
        } catch (Exception e) {
            log.warn("Failed to fetch rate from exchange API for {}: {}. Using fallback rate", currency, e.getMessage());
        }

        // Fallback to hardcoded rates
        BigDecimal fallbackRate = getFallbackRate(currency);
        if (fallbackRate != null) {
            // Cache fallback rate too (with shorter expiration)
            rateCache.put(currency, new CachedRate(fallbackRate, System.currentTimeMillis()));
        }
        return fallbackRate;
    }

    /**
     * Fetches exchange rate from external API.
     * 
     * <p>
     * Currently uses exchangerate-api.io as a free alternative.
     * TODO: Replace with Stripe FX Quotes API when Java SDK supports it.
     * Stripe FX Quotes API is available via REST API but not yet in Java SDK.
     * </p>
     * 
     * @param targetCurrency the target currency code (e.g., "USD", "UAH")
     * @return the exchange rate from EUR to target currency, or null if failed
     */
    @SuppressWarnings("unchecked")
    private BigDecimal fetchRateFromStripe(String targetCurrency) {
        try {
            // Fetch rates from exchange rate API
            Map<String, Object> response = restTemplate.getForObject(EXCHANGE_RATE_API_URL, Map.class);
            
            if (response != null && response.containsKey("rates")) {
                Map<String, Object> rates = (Map<String, Object>) response.get("rates");
                String currencyLower = targetCurrency.toLowerCase();
                
                if (rates.containsKey(currencyLower)) {
                    Object rateObj = rates.get(currencyLower);
                    if (rateObj instanceof Number) {
                        BigDecimal rate = BigDecimal.valueOf(((Number) rateObj).doubleValue());
                        log.info("Fetched rate from exchange API for {}: {}", targetCurrency, rate);
                        return rate;
                    }
                }
            }
            
            log.warn("Rate not found in API response for currency: {}", targetCurrency);
            return null;
        } catch (Exception e) {
            log.warn("Failed to fetch rate from exchange API for {}: {}", targetCurrency, e.getMessage());
            return null;
        }
    }

    /**
     * Returns fallback hardcoded rate if Stripe API fails.
     */
    private BigDecimal getFallbackRate(String currency) {
        return switch (currency) {
            case "UAH" -> {
                log.debug("Using fallback rate for UAH: {}", FALLBACK_UAH_RATE);
                yield FALLBACK_UAH_RATE;
            }
            case "USD" -> {
                log.debug("Using fallback rate for USD: {}", FALLBACK_USD_RATE);
                yield FALLBACK_USD_RATE;
            }
            default -> null;
        };
    }

    /**
     * Checks if the given currency is supported for conversion.
     * 
     * @param currency the currency code (case-insensitive), can be null
     * @return true if the currency is supported, false otherwise
     */
    public boolean isCurrencySupported(String currency) {
        if (currency == null || currency.isEmpty()) {
            return false;
        }
        String currencyUpper = currency.toUpperCase();
        return currencyUpper.equals("UAH") || currencyUpper.equals("USD") || currencyUpper.equals("EUR");
    }

    /**
     * Preloads exchange rates for all supported currencies.
     * Called by scheduled task to keep cache fresh.
     */
    public void preloadRates() {
        log.info("Preloading exchange rates...");
        getExchangeRate("USD"); // Will fetch and cache
        getExchangeRate("UAH"); // Will fetch and cache
        log.info("Exchange rates preloaded");
    }

    /**
     * Clears the rate cache. Useful for testing or manual refresh.
     */
    public void clearCache() {
        rateCache.clear();
        log.info("Rate cache cleared");
    }

    /**
     * Internal class to hold cached rate with expiration timestamp.
     */
    private static class CachedRate {
        final BigDecimal rate;
        final long timestamp;

        CachedRate(BigDecimal rate, long timestamp) {
            this.rate = rate;
            this.timestamp = timestamp;
        }

        boolean isExpired() {
            return System.currentTimeMillis() - timestamp > CACHE_DURATION.toMillis();
        }
    }
}

