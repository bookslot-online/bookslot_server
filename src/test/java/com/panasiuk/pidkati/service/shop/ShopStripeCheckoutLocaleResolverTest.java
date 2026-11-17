package com.panasiuk.pidkati.service.shop;

import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShopStripeCheckoutLocaleResolverTest {

    @Test
    void resolve_usesSiteLocaleWhenSupported() {
        assertEquals(SessionCreateParams.Locale.DE, ShopStripeCheckoutLocaleResolver.resolve("de", "en-US"));
        assertEquals(SessionCreateParams.Locale.EN, ShopStripeCheckoutLocaleResolver.resolve("en", "de-DE"));
        assertEquals(SessionCreateParams.Locale.PT_BR, ShopStripeCheckoutLocaleResolver.resolve("pt-BR", "en-US"));
        assertEquals(SessionCreateParams.Locale.CS, ShopStripeCheckoutLocaleResolver.resolve("cs", "en-US"));
        assertEquals(SessionCreateParams.Locale.PL, ShopStripeCheckoutLocaleResolver.resolve("pl", "en-US"));
        assertEquals(SessionCreateParams.Locale.RU, ShopStripeCheckoutLocaleResolver.resolve("ru", "en-US"));
    }

    @Test
    void resolve_fallsBackToDeviceWhenSiteUnsupported() {
        assertEquals(SessionCreateParams.Locale.RU, ShopStripeCheckoutLocaleResolver.resolve("uk", "ru-RU"));
        assertEquals(SessionCreateParams.Locale.EN_GB, ShopStripeCheckoutLocaleResolver.resolve("uk", "en-GB"));
    }

    @Test
    void resolve_defaultsToEnglishWhenNothingMatches() {
        assertEquals(SessionCreateParams.Locale.EN, ShopStripeCheckoutLocaleResolver.resolve("uk", "xx-YY"));
        assertEquals(SessionCreateParams.Locale.EN, ShopStripeCheckoutLocaleResolver.resolve(null, null));
    }
}
