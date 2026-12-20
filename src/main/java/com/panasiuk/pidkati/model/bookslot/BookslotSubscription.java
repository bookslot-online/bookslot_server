package com.panasiuk.pidkati.model.bookslot;

import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingStatus;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_subscriptions")
public class BookslotSubscription {

    @Id
    private String id;

    @Indexed(unique = true)
    private String workspaceId;

    private BookslotBillingStatus status = BookslotBillingStatus.NONE;
    private Instant trialEndsAt;
    private Instant pastDueSince;
    @Indexed(unique = true, sparse = true)
    private String stripeCustomerId;
    @Indexed(unique = true, sparse = true)
    private String stripeCheckoutSessionId;
    @Indexed(unique = true, sparse = true)
    private String stripeSubscriptionId;
    private Instant currentPeriodEnd;
    private boolean cancelAtPeriodEnd;
    private String priceId;
}
