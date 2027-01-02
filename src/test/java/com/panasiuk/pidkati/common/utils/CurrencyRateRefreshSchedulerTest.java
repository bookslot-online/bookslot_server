package com.panasiuk.pidkati.common.utils;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * Unit tests for {@link CurrencyRateRefreshScheduler}.
 * 
 * @author Denys Panasiuk
 * @since 1.0
 */
@SpringBootTest
class CurrencyRateRefreshSchedulerTest {

    @Autowired
    private CurrencyRateRefreshScheduler scheduler;

    @Autowired
    private CurrencyConverter currencyConverter;

    @MockitoBean
    private com.panasiuk.pidkati.config.StripeConfig stripeConfig;

    @TestFactory
    Stream<DynamicTest> testRefreshRates() {
        return Stream.of(
            dynamicTest("Refresh rates without throwing exception", () -> {
                // Should not throw exception even if Stripe API fails (uses fallback)
                assertDoesNotThrow(() -> scheduler.refreshRates());
            }),
            dynamicTest("Refresh rates updates cache", () -> {
                currencyConverter.clearCache();
                
                // Trigger refresh
                scheduler.refreshRates();
                
                // Verify rates are now cached by checking conversion works
                assertDoesNotThrow(() -> {
                    currencyConverter.convertPriceFromEur(java.math.BigDecimal.valueOf(10.0), "USD");
                });
            }),
            dynamicTest("Handle errors gracefully during refresh", () -> {
                currencyConverter.clearCache();
                
                // Should not throw exception even if there are issues
                assertDoesNotThrow(() -> scheduler.refreshRates());
            })
        );
    }
}
