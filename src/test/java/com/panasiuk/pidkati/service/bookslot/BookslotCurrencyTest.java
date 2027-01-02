package com.panasiuk.pidkati.service.bookslot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookslotCurrencyTest {

    @Test
    void sanitizeOrDefault_fallsBackToCzk() {
        assertEquals("CZK", BookslotCurrency.sanitizeOrDefault(null));
        assertEquals("CZK", BookslotCurrency.sanitizeOrDefault(""));
        assertEquals("CZK", BookslotCurrency.sanitizeOrDefault("nope"));
    }

    @Test
    void sanitizeOrDefault_uppercasesIsoCode() {
        assertEquals("UAH", BookslotCurrency.sanitizeOrDefault("uah"));
        assertEquals("EUR", BookslotCurrency.sanitizeOrDefault(" EUR "));
    }

    @Test
    void requireIso_rejectsInvalid() {
        assertThrows(IllegalArgumentException.class, () -> BookslotCurrency.requireIso("ZZZ"));
        assertThrows(IllegalArgumentException.class, () -> BookslotCurrency.requireIso(""));
    }

    @Test
    void optionalOverride_blankMeansInherit() {
        assertNull(BookslotCurrency.optionalOverride(null));
        assertNull(BookslotCurrency.optionalOverride("  "));
        assertEquals("PLN", BookslotCurrency.optionalOverride("pln"));
    }

    @Test
    void resolve_prefersTreatmentOverride() {
        assertEquals("EUR", BookslotCurrency.resolve("CZK", "eur"));
        assertEquals("UAH", BookslotCurrency.resolve("UAH", null));
        assertEquals("CZK", BookslotCurrency.resolve(null, null));
    }
}
