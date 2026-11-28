package com.panasiuk.pidkati.service.bookslot.billing;

import java.time.Duration;
import java.time.Instant;

public final class BookslotBillingAccess {
    public static final int TRIAL_DAYS = 14;
    public static final int PAST_DUE_GRACE_DAYS = 7;

    private BookslotBillingAccess() {}

    public static BookslotBillingStatus effectiveStatus(
            BookslotBillingStatus status,
            Instant trialEndsAt,
            Instant pastDueSince,
            Instant now) {
        if (status == null || status == BookslotBillingStatus.NONE) {
            return BookslotBillingStatus.NONE;
        }
        if (status == BookslotBillingStatus.COMPED || status == BookslotBillingStatus.ACTIVE) {
            return status;
        }
        if (status == BookslotBillingStatus.TRIAL) {
            if (trialEndsAt != null && now.isBefore(trialEndsAt)) {
                return BookslotBillingStatus.TRIAL;
            }
            return BookslotBillingStatus.UNPAID;
        }
        if (status == BookslotBillingStatus.PAST_DUE) {
            if (pastDueSince == null) {
                return BookslotBillingStatus.PAST_DUE;
            }
            Instant graceEnd = pastDueSince.plus(Duration.ofDays(PAST_DUE_GRACE_DAYS));
            if (now.isBefore(graceEnd)) {
                return BookslotBillingStatus.PAST_DUE;
            }
            return BookslotBillingStatus.UNPAID;
        }
        return status;
    }

    public static boolean bookingsEnabled(
            BookslotBillingStatus status,
            Instant trialEndsAt,
            Instant pastDueSince,
            Instant now) {
        BookslotBillingStatus effective = effectiveStatus(status, trialEndsAt, pastDueSince, now);
        return effective == BookslotBillingStatus.COMPED
                || effective == BookslotBillingStatus.ACTIVE
                || effective == BookslotBillingStatus.TRIAL
                || effective == BookslotBillingStatus.PAST_DUE;
    }
}