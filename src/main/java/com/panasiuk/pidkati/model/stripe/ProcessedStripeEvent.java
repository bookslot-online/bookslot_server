package com.panasiuk.pidkati.model.stripe;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Record of a Stripe event id that has already been processed. The unique {@code id} (the Stripe event id,
 * e.g. {@code evt_...}) makes duplicate webhook deliveries idempotent: a second insert for the same event id
 * fails and the event is acknowledged without reprocessing.
 */
@Getter
@Setter
@Accessors(chain = true)
@Document(collection = "processed_stripe_events")
public class ProcessedStripeEvent {

    @Id
    private String id;

    private String type;

    private LocalDateTime processedAt;
}
