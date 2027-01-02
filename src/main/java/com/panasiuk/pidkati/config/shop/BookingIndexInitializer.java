package com.panasiuk.pidkati.config.shop;

import com.panasiuk.pidkati.model.shop.BookingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

/**
 * Ensures the one-active-pending-booking-per-user unique partial index exists on {@code shop_orders}.
 *
 * <p>Equivalent to {@code UNIQUE (customerUserLogin) WHERE bookingStatus = 'PENDING'} — physically prevents
 * more than one PENDING booking per user even under concurrent checkout attempts.</p>
 *
 * <p>Created programmatically (rather than via {@code @CompoundIndex}) so creation is guaranteed regardless of
 * Spring Data MongoDB auto-index-creation settings, and so the partial filter expression is explicit.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BookingIndexInitializer {

    public static final String COLLECTION = "shop_orders";
    public static final String INDEX_NAME = "booking_pending_unique_per_user";

    private final MongoTemplate mongoTemplate;

    @EventListener(ApplicationReadyEvent.class)
    public void ensureActivePendingBookingIndex() {
        IndexOperations indexOps = mongoTemplate.indexOps(COLLECTION);
        Index index = new Index()
                .on("customerUserLogin", Sort.Direction.ASC)
                .named(INDEX_NAME)
                .unique()
                .partial(PartialIndexFilter.of(Criteria.where("bookingStatus").is(BookingStatus.PENDING.name())));
        try {
            indexOps.ensureIndex(index);
            log.info("Ensured unique partial index {} on {}", INDEX_NAME, COLLECTION);
        } catch (Exception e) {
            log.warn("Could not ensure index {} on {}: {}", INDEX_NAME, COLLECTION, e.getMessage());
        }
    }
}
