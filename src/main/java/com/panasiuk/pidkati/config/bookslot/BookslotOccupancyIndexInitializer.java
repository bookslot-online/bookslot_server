package com.panasiuk.pidkati.config.bookslot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.stereotype.Component;

/**
 * Ensures occupancy uniqueness and reservation overlap-query indexes exist.
 *
 * <p>Created programmatically (rather than relying on {@code @CompoundIndex}) so creation is
 * guaranteed regardless of Spring Data MongoDB auto-index-creation settings.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BookslotOccupancyIndexInitializer {

    public static final String OCCUPANCY_COLLECTION = "bookslot_slot_occupancy";
    public static final String RESERVATION_COLLECTION = "bookslot_reservations";
    public static final String OCCUPANCY_INDEX_NAME = "workspace_slot_unique";
    public static final String RESERVATION_INDEX_NAME = "workspace_startsAt";
    public static final String RESERVATION_EXTERNAL_EVENT_INDEX_NAME = "workspace_external_event";

    private static final Document EXTERNAL_EVENT_PARTIAL_FILTER =
            Document.parse("{ 'externalEventUid': { $type: 'string' } }");

    private final MongoTemplate mongoTemplate;

    @EventListener(ApplicationReadyEvent.class)
    public void ensureIndexes() {
        ensureUniqueOccupancyIndex();
        ensureReservationLookupIndex();
        ensureExternalEventIndex();
    }

    private void ensureUniqueOccupancyIndex() {
        Index index = new Index()
                .on("workspaceId", Sort.Direction.ASC)
                .on("slotStart", Sort.Direction.ASC)
                .named(OCCUPANCY_INDEX_NAME)
                .unique();
        ensureOptional(OCCUPANCY_COLLECTION, OCCUPANCY_INDEX_NAME, index);
    }

    private void ensureReservationLookupIndex() {
        Index index = new Index()
                .on("workspaceId", Sort.Direction.ASC)
                .on("startsAt", Sort.Direction.ASC)
                .named(RESERVATION_INDEX_NAME);
        ensureOptional(RESERVATION_COLLECTION, RESERVATION_INDEX_NAME, index);
    }

    private void ensureExternalEventIndex() {
        Index index = new Index()
                .on("workspaceId", Sort.Direction.ASC)
                .on("externalSource", Sort.Direction.ASC)
                .on("externalEventUid", Sort.Direction.ASC)
                .on("startsAt", Sort.Direction.ASC)
                .named(RESERVATION_EXTERNAL_EVENT_INDEX_NAME)
                .unique()
                .partial(PartialIndexFilter.of(EXTERNAL_EVENT_PARTIAL_FILTER));
        ensureRequired(RESERVATION_COLLECTION, RESERVATION_EXTERNAL_EVENT_INDEX_NAME, index);
    }

    private void ensureOptional(String collection, String indexName, Index index) {
        try {
            ensureRequired(collection, indexName, index);
        } catch (Exception e) {
            log.warn("Could not ensure index {} on {}: {}", indexName, collection, e.getMessage());
        }
    }

    private void ensureRequired(String collection, String indexName, Index index) {
        IndexOperations indexOps = mongoTemplate.indexOps(collection);
        indexOps.ensureIndex(index);
        log.info("Ensured index {} on {}", indexName, collection);
    }
}
