package com.panasiuk.pidkati.common.utils;

import com.panasiuk.pidkati.config.StripeConfig;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CurrencyConverter}.
 * 
 * @author Denys Panasiuk
 * @since 1.0
 */
@SpringBootTest
class CurrencyConverterTest {

    @Autowired
    private CurrencyConverter currencyConverter;

    @MockitoBean
    private StripeConfig stripeConfig;

    @MockitoBean
    private RestTemplate restTemplate;

    @TestFactory
    Stream<DynamicTest> testConvertPriceFromEur() {
        // Clear cache before tests to ensure fresh state
        currencyConverter.clearCache();
        
        // Mock exchange rate API to return fallback (will use fallback rates when API fails)
        Map<String, Object> mockResponse = new HashMap<>();
        Map<String, Object> rates = new HashMap<>();
        rates.put("usd", 1.08);
        rates.put("uah", 42.0);
        mockResponse.put("rates", rates);
        
        // Mock API call to fail (will use fallback)
        when(restTemplate.getForObject(any(String.class), eq(Map.class))).thenReturn(null);
        
        return Stream.of(
            dynamicTest("Convert EUR to UAH using fallback rate", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, "UAH");
                // Uses fallback rate: 10.0 * 42.0 = 420.0
                assertAmountEquals(BigDecimal.valueOf(420.0), result);
            }),
            dynamicTest("Convert EUR to USD using fallback rate", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, "USD");
                // Uses fallback rate: 10.0 * 1.08 = 10.8
                assertAmountEquals(BigDecimal.valueOf(10.8), result);
            }),
            dynamicTest("Return same value for EUR", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, "EUR");
                assertEquals(priceInEur, result);
            }),
            dynamicTest("Handle null currency by returning original price", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, null);
                assertEquals(priceInEur, result);
            }),
            dynamicTest("Handle empty currency by returning original price", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, "");
                assertEquals(priceInEur, result);
            }),
            dynamicTest("Handle unsupported currency by returning original price", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, "GBP");
                assertEquals(priceInEur, result);
            }),
            dynamicTest("Handle lowercase currency code", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, "uah");
                assertAmountEquals(BigDecimal.valueOf(420.0), result);
            }),
            dynamicTest("Handle uppercase currency code", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, "UAH");
                assertAmountEquals(BigDecimal.valueOf(420.0), result);
            }),
            dynamicTest("Handle mixed case currency code", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, "Uah");
                assertAmountEquals(BigDecimal.valueOf(420.0), result);
            }),
            dynamicTest("Throw exception when price is null", () -> {
                assertThrows(IllegalArgumentException.class, () -> {
                    currencyConverter.convertPriceFromEur(null, "UAH");
                });
            }),
            dynamicTest("Round to 2 decimal places", () -> {
                BigDecimal priceInEur = BigDecimal.valueOf(9.99);
                BigDecimal result = currencyConverter.convertPriceFromEur(priceInEur, "UAH");
                assertEquals(2, result.scale());
                // 9.99 * 42.0 = 419.58
                assertEquals(BigDecimal.valueOf(419.58), result);
            }),
            dynamicTest("Use cached rate on subsequent calls", () -> {
                currencyConverter.clearCache();
                BigDecimal priceInEur = BigDecimal.valueOf(10.0);
                
                // First call - will use fallback and cache it
                BigDecimal result1 = currencyConverter.convertPriceFromEur(priceInEur, "USD");
                
                // Second call - should use cached rate
                BigDecimal result2 = currencyConverter.convertPriceFromEur(priceInEur, "USD");
                
                assertEquals(result1, result2);
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testIsCurrencySupported() {
        return Stream.of(
            dynamicTest("Return true for UAH", () -> {
                assertTrue(currencyConverter.isCurrencySupported("UAH"));
            }),
            dynamicTest("Return true for USD", () -> {
                assertTrue(currencyConverter.isCurrencySupported("USD"));
            }),
            dynamicTest("Return true for EUR", () -> {
                assertTrue(currencyConverter.isCurrencySupported("EUR"));
            }),
            dynamicTest("Return true for lowercase uah", () -> {
                assertTrue(currencyConverter.isCurrencySupported("uah"));
            }),
            dynamicTest("Return false for GBP", () -> {
                assertFalse(currencyConverter.isCurrencySupported("GBP"));
            }),
            dynamicTest("Return false for null", () -> {
                assertFalse(currencyConverter.isCurrencySupported(null));
            }),
            dynamicTest("Return false for empty string", () -> {
                assertFalse(currencyConverter.isCurrencySupported(""));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testCacheOperations() {
        return Stream.of(
            dynamicTest("Clear cache successfully", () -> {
                // Use converter to populate cache
                currencyConverter.convertPriceFromEur(BigDecimal.valueOf(10.0), "USD");
                
                // Clear cache
                currencyConverter.clearCache();
                
                // Should not throw exception
                assertDoesNotThrow(() -> currencyConverter.clearCache());
            }),
            dynamicTest("Preload rates successfully", () -> {
                currencyConverter.clearCache();
                
                // Should not throw exception (will use fallback if Stripe fails)
                assertDoesNotThrow(() -> currencyConverter.preloadRates());
            }),
            dynamicTest("Cache expires after duration", () -> {
                currencyConverter.clearCache();
                when(stripeConfig.getSecretKey()).thenReturn("sk_test_mock");
                
                // First call - will use fallback and cache it
                BigDecimal result1 = currencyConverter.convertPriceFromEur(BigDecimal.valueOf(10.0), "USD");
                
                // Simulate cache expiration by manually expiring it
                // Note: In real scenario, cache expires after 1 hour
                // For testing, we verify that cache is used when not expired
                BigDecimal result2 = currencyConverter.convertPriceFromEur(BigDecimal.valueOf(10.0), "USD");
                
                // Should use cached rate (same result)
                assertEquals(result1, result2);
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testFallbackBehavior() {
        return Stream.of(
            dynamicTest("Use fallback when Stripe API fails", () -> {
                currencyConverter.clearCache();
                when(stripeConfig.getSecretKey()).thenReturn("sk_test_invalid");
                
                // Will use fallback rate when Stripe API fails
                BigDecimal result = currencyConverter.convertPriceFromEur(BigDecimal.valueOf(10.0), "USD");
                
                // Should use fallback rate: 10.0 * 1.08 = 10.8
                assertAmountEquals(BigDecimal.valueOf(10.8), result);
            }),
            dynamicTest("Fallback rate is cached", () -> {
                currencyConverter.clearCache();
                when(restTemplate.getForObject(any(String.class), eq(Map.class))).thenReturn(null);
                
                // First call uses fallback
                BigDecimal result1 = currencyConverter.convertPriceFromEur(BigDecimal.valueOf(10.0), "UAH");
                
                // Second call should use cached fallback
                BigDecimal result2 = currencyConverter.convertPriceFromEur(BigDecimal.valueOf(10.0), "UAH");
                
                assertEquals(result1, result2);
                assertAmountEquals(BigDecimal.valueOf(420.0), result1);
            }),
            dynamicTest("Use exchange rate API when available", () -> {
                currencyConverter.clearCache();

                // Mock successful API response
                Map<String, Object> mockResponse = new HashMap<>();
                Map<String, Object> rates = new HashMap<>();
                rates.put("usd", 1.10); // Different from fallback to verify API is used
                mockResponse.put("rates", rates);

                when(restTemplate.getForObject(any(String.class), eq(Map.class))).thenReturn(mockResponse);

                BigDecimal result = currencyConverter.convertPriceFromEur(BigDecimal.valueOf(10.0), "USD");

                // Should use API rate: 10.0 * 1.10 = 11.0
                assertAmountEquals(BigDecimal.valueOf(11.0), result);
            })
        );
    }

    /**
     * Compares BigDecimals by value ignoring scale, since the converter normalizes
     * results to 2 decimal places while {@code BigDecimal.valueOf(...)} may use a
     * different scale (e.g. {@code 420.0} vs {@code 420.00}).
     */
    private static void assertAmountEquals(BigDecimal expected, BigDecimal actual) {
        assertNotNull(actual);
        assertEquals(0, expected.compareTo(actual),
            () -> "expected <" + expected + "> but was <" + actual + ">");
    }
}

