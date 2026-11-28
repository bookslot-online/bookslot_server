package com.panasiuk.pidkati.service.bookslot.billing;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotBillingAccessTest {

    private static final Instant T0 = Instant.parse("2026-11-28T10:00:00Z");

    @Test
    void trialStillOpen_bookingsEnabled() {
        Instant end = T0.plusSeconds(86400);
        assertEquals(BookslotBillingStatus.TRIAL,
                BookslotBillingAccess.effectiveStatus(BookslotBillingStatus.TRIAL, end, null, false, null, T0));
        assertTrue(BookslotBillingAccess.bookingsEnabled(BookslotBillingStatus.TRIAL, end, null, false, null, T0));
    }

    @Test
    void trialExpired_becomesUnpaid_andFreezesBookings() {
        Instant end = T0.minusSeconds(1);
        assertEquals(BookslotBillingStatus.UNPAID,
                BookslotBillingAccess.effectiveStatus(BookslotBillingStatus.TRIAL, end, null, false, null, T0));
        assertFalse(BookslotBillingAccess.bookingsEnabled(BookslotBillingStatus.TRIAL, end, null, false, null, T0));
    }

    @Test
    void pastDueInsideGrace_bookingsEnabled() {
        Instant since = T0.minusSeconds(2 * 86400);
        assertEquals(BookslotBillingStatus.PAST_DUE,
                BookslotBillingAccess.effectiveStatus(BookslotBillingStatus.PAST_DUE, null, since, false, null, T0));
        assertTrue(BookslotBillingAccess.bookingsEnabled(BookslotBillingStatus.PAST_DUE, null, since, false, null, T0));
    }

    @Test
    void pastDueAfterGrace_freezes() {
        Instant since = T0.minusSeconds(8 * 86400L);
        assertEquals(BookslotBillingStatus.UNPAID,
                BookslotBillingAccess.effectiveStatus(BookslotBillingStatus.PAST_DUE, null, since, false, null, T0));
        assertFalse(BookslotBillingAccess.bookingsEnabled(BookslotBillingStatus.PAST_DUE, null, since, false, null, T0));
    }

    @Test
    void activeAndCompedAlwaysBook() {
        assertTrue(BookslotBillingAccess.bookingsEnabled(BookslotBillingStatus.ACTIVE, null, null, false, null, T0));
        assertTrue(BookslotBillingAccess.bookingsEnabled(BookslotBillingStatus.COMPED, null, null, false, null, T0));
    }

    @Test
    void canceledAndNoneDoNotBook() {
        assertFalse(BookslotBillingAccess.bookingsEnabled(BookslotBillingStatus.CANCELED, null, null, false, null, T0));
        assertFalse(BookslotBillingAccess.bookingsEnabled(BookslotBillingStatus.NONE, null, null, false, null, T0));
        assertFalse(BookslotBillingAccess.bookingsEnabled(BookslotBillingStatus.UNPAID, null, null, false, null, T0));
    }

    @Test
    void activeCancelAtPeriodEnd_futurePeriodEnd_staysActiveAndBookingsOn() {
        Instant periodEnd = T0.plusSeconds(86400);
        assertEquals(BookslotBillingStatus.ACTIVE,
                BookslotBillingAccess.effectiveStatus(
                        BookslotBillingStatus.ACTIVE, null, null, true, periodEnd, T0));
        assertTrue(BookslotBillingAccess.bookingsEnabled(
                BookslotBillingStatus.ACTIVE, null, null, true, periodEnd, T0));
    }

    @Test
    void activeCancelAtPeriodEnd_periodEndPassed_becomesCanceledAndFreezes() {
        Instant periodEnd = T0.minusSeconds(1);
        assertEquals(BookslotBillingStatus.CANCELED,
                BookslotBillingAccess.effectiveStatus(
                        BookslotBillingStatus.ACTIVE, null, null, true, periodEnd, T0));
        assertFalse(BookslotBillingAccess.bookingsEnabled(
                BookslotBillingStatus.ACTIVE, null, null, true, periodEnd, T0));
    }

    @Test
    void activeWithoutCancelFlag_ignoresPastPeriodEnd() {
        Instant periodEnd = T0.minusSeconds(86_400);
        assertEquals(BookslotBillingStatus.ACTIVE,
                BookslotBillingAccess.effectiveStatus(
                        BookslotBillingStatus.ACTIVE, null, null, false, periodEnd, T0));
        assertTrue(BookslotBillingAccess.bookingsEnabled(
                BookslotBillingStatus.ACTIVE, null, null, false, periodEnd, T0));
    }
}
