package com.panasiuk.pidkati.service.bookslot.billing;

import java.time.Duration;
import java.time.Instant;

public final class BookslotBillingAccess {
    public static final int TRIAL_DAYS = 14;
    public static final int PAST_DUE_GRACE_DAYS = 7;

    private BookslotBillingAccess() {}

    public record Policy(
            BookslotBillingStatus status,
            Instant trialEndsAt,
            Instant pastDueSince,
            boolean cancelAtPeriodEnd,
            Instant currentPeriodEnd) {}

    public static BookslotBillingStatus effectiveStatus(
            BookslotBillingStatus status,
            Instant trialEndsAt,
            Instant pastDueSince,
            boolean cancelAtPeriodEnd,
            Instant currentPeriodEnd,
            Instant now) {
        return effectiveStatus(new Policy(status, trialEndsAt, pastDueSince, cancelAtPeriodEnd, currentPeriodEnd), now);
    }

    public static BookslotBillingStatus effectiveStatus(Policy policy, Instant now) {
        BookslotBillingStatus status = policy == null ? null : policy.status();
        Instant trialEndsAt = policy == null ? null : policy.trialEndsAt();
        Instant pastDueSince = policy == null ? null : policy.pastDueSince();
        if (status == null || status == BookslotBillingStatus.NONE) {
            return BookslotBillingStatus.NONE;
        }
        if (status == BookslotBillingStatus.COMPED) {
            return status;
        }
        if (status == BookslotBillingStatus.ACTIVE) {
            if (policy.cancelAtPeriodEnd()
                    && policy.currentPeriodEnd() != null
                    && now != null
                    && !now.isBefore(policy.currentPeriodEnd())) {
                return BookslotBillingStatus.CANCELED;
            }
            return BookslotBillingStatus.ACTIVE;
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
            boolean cancelAtPeriodEnd,
            Instant currentPeriodEnd,
            Instant now) {
        return bookingsEnabled(new Policy(status, trialEndsAt, pastDueSince, cancelAtPeriodEnd, currentPeriodEnd), now);
    }

    public static boolean bookingsEnabled(Policy policy, Instant now) {
        BookslotBillingStatus effective = effectiveStatus(policy, now);
        return effective == BookslotBillingStatus.COMPED
                || effective == BookslotBillingStatus.ACTIVE
                || effective == BookslotBillingStatus.TRIAL
                || effective == BookslotBillingStatus.PAST_DUE;
    }
}