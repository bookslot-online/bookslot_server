package com.panasiuk.pidkati.service.phone;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PhoneNumberNormalizerTest {

    private final PhoneNumberNormalizer normalizer = new PhoneNumberNormalizer();

    @Test
    void czechMobileWithCountryCodeStaysE164() {
        assertEquals("+420723140416", normalizer.normalize("+420723140416"));
        assertEquals("+420723140416", normalizer.normalize("+420 723 140 416"));
        assertEquals("+420723140416", normalizer.normalize("420723140416"));
    }

    @Test
    void czechMobileNationalDigitsGetCountryCode() {
        assertEquals("+420723140416", normalizer.normalize("723140416"));
        assertEquals("+420723140416", normalizer.normalize("723 140 416"));
        assertEquals("+420723140416", normalizer.normalize("0723140416"));
    }

    @Test
    void czechMobileWithStrayPlusIsStillCzech() {
        assertEquals("+420723140416", normalizer.normalize("+723140416"));
    }

    @Test
    void otherCountryE164IsUnchanged() {
        assertEquals("+380501112233", normalizer.normalize("+380 50 111 22 33"));
        assertEquals("+380501112233", normalizer.normalize("380501112233"));
    }

    @Test
    void rejectsBlank() {
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(" "));
    }
}
