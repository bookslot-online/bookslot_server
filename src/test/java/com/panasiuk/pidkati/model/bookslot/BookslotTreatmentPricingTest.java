package com.panasiuk.pidkati.model.bookslot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotTreatmentPricingTest {

    @Test
    void resolve_legacyRootFieldsAreFixed() {
        BookslotTreatment t = new BookslotTreatment()
                .setPriceMinorUnits(65000)
                .setDurationMinutes(60);
        BookslotTreatmentPricing p = BookslotTreatmentPricing.resolve(t);
        assertEquals(BookslotPricingMode.FIXED, p.getMode());
        assertEquals(65000L, p.getAmountMinorUnits());
        assertEquals(60, p.getDurationMinutes());
        assertFalse(BookslotTreatmentPricing.isHourly(p));
    }

    @Test
    void resolve_prefersNestedPricing() {
        BookslotTreatment t = new BookslotTreatment()
                .setPriceMinorUnits(1)
                .setDurationMinutes(15)
                .setPricing(new BookslotTreatmentPricing()
                        .setMode(BookslotPricingMode.HOURLY)
                        .setAmountMinorUnits(150000)
                        .setMinDurationMinutes(60)
                        .setMaxDurationMinutes(360));
        BookslotTreatmentPricing p = BookslotTreatmentPricing.resolve(t);
        assertEquals(BookslotPricingMode.HOURLY, p.getMode());
        assertEquals(150000L, p.getAmountMinorUnits());
        assertEquals(60, p.getMinDurationMinutes());
        assertTrue(BookslotTreatmentPricing.isHourly(p));
    }

    @Test
    void validate_rejectsHourlyNotMultipleOf30() {
        BookslotTreatmentPricing p = new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.HOURLY)
                .setAmountMinorUnits(100)
                .setMinDurationMinutes(45)
                .setMaxDurationMinutes(120);
        assertThrows(IllegalArgumentException.class, () -> BookslotTreatmentPricing.validate(p));
    }

    @Test
    void validate_rejectsMaxBelowMin() {
        BookslotTreatmentPricing p = new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.HOURLY)
                .setAmountMinorUnits(100)
                .setMinDurationMinutes(120)
                .setMaxDurationMinutes(60);
        assertThrows(IllegalArgumentException.class, () -> BookslotTreatmentPricing.validate(p));
    }

    @Test
    void validate_rejectsNonPositiveAmount() {
        BookslotTreatmentPricing p = new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.FIXED)
                .setAmountMinorUnits(0)
                .setDurationMinutes(45);
        assertThrows(IllegalArgumentException.class, () -> BookslotTreatmentPricing.validate(p));
    }

    @Test
    void bookedDuration_hourlyRequiresRequestedInRange() {
        BookslotTreatmentPricing p = new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.HOURLY)
                .setAmountMinorUnits(150000)
                .setMinDurationMinutes(60)
                .setMaxDurationMinutes(240);
        assertEquals(90, BookslotTreatmentPricing.bookedDuration(p, 90));
        assertThrows(IllegalArgumentException.class, () -> BookslotTreatmentPricing.bookedDuration(p, null));
        assertThrows(IllegalArgumentException.class, () -> BookslotTreatmentPricing.bookedDuration(p, 45));
        assertThrows(IllegalArgumentException.class, () -> BookslotTreatmentPricing.bookedDuration(p, 300));
    }

    @Test
    void bookedDuration_fixedIgnoresRequested() {
        BookslotTreatmentPricing p = new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.FIXED)
                .setAmountMinorUnits(45000)
                .setDurationMinutes(45);
        assertEquals(45, BookslotTreatmentPricing.bookedDuration(p, 90));
        assertEquals(45, BookslotTreatmentPricing.bookedDuration(p, null));
    }

    @Test
    void quote_hourlyRoundsNearest() {
        BookslotTreatmentPricing p = new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.HOURLY)
                .setAmountMinorUnits(150000)
                .setMinDurationMinutes(60)
                .setMaxDurationMinutes(360);
        assertEquals(525000L, BookslotTreatmentPricing.quoteMinorUnits(p, 210));
        BookslotTreatmentPricing odd = new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.HOURLY)
                .setAmountMinorUnits(99)
                .setMinDurationMinutes(30)
                .setMaxDurationMinutes(120);
        assertEquals(149L, BookslotTreatmentPricing.quoteMinorUnits(odd, 90));
    }

    @Test
    void quote_fixedIsAmount() {
        BookslotTreatmentPricing p = new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.FIXED)
                .setAmountMinorUnits(45000)
                .setDurationMinutes(45);
        assertEquals(45000L, BookslotTreatmentPricing.quoteMinorUnits(p, 45));
    }

    @Test
    void applyMirrors_hourlyWritesRateAndMin() {
        BookslotTreatment t = new BookslotTreatment();
        BookslotTreatmentPricing p = new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.HOURLY)
                .setAmountMinorUnits(150000)
                .setMinDurationMinutes(60)
                .setMaxDurationMinutes(240);
        BookslotTreatmentPricing.applyMirrors(t, p);
        assertEquals(150000L, t.getPriceMinorUnits());
        assertEquals(60, t.getDurationMinutes());
        assertEquals(p, t.getPricing());
    }
}
