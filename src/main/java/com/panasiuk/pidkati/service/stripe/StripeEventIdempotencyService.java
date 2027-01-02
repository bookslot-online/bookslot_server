package com.panasiuk.pidkati.service.stripe;

import com.panasiuk.pidkati.model.stripe.ProcessedStripeEvent;
import com.panasiuk.pidkati.repository.stripe.ProcessedStripeEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Makes Stripe webhook handling idempotent by recording each processed event id in MongoDB with a unique key.
 *
 * <p>{@link #tryAcquire(String, String)} returns {@code true} the first time an event id is seen (allowing the
 * caller to process the event) and {@code false} on any duplicate delivery (the caller acks without
 * reprocessing). The unique constraint on the document id guarantees correctness even under concurrent
 * deliveries of the same event.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StripeEventIdempotencyService {

    private final ProcessedStripeEventRepository processedStripeEventRepository;

    public boolean tryAcquire(String eventId, String type) {
        if (eventId == null || eventId.isBlank()) {
            return false;
        }
        try {
            ProcessedStripeEvent record = new ProcessedStripeEvent()
                    .setId(eventId)
                    .setType(type)
                    .setProcessedAt(LocalDateTime.now());
            processedStripeEventRepository.save(record);
            return true;
        } catch (DuplicateKeyException already) {
            log.info("Duplicate Stripe event ignored (idempotent): {}", eventId);
            return false;
        }
    }
}
