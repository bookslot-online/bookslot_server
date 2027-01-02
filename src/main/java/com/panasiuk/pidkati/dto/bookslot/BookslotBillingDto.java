package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingStatus;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.Instant;

@Getter
@Setter
@Accessors(chain = true)
public class BookslotBillingDto {
    private String workspaceId;
    private BookslotBillingStatus status;
    private BookslotBillingStatus storedStatus;
    private boolean bookingsEnabled;
    private Instant trialEndsAt;
    private Instant currentPeriodEnd;
    private boolean cancelAtPeriodEnd;
    private boolean checkoutConfigured;
    private String priceLabel;
    private boolean paymentsEnabled;
}
