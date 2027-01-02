package com.panasiuk.pidkati.config.bookslot;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotOccupancyIndexInitializerTest {

    @Mock
    private MongoTemplate mongoTemplate;
    @Mock
    private IndexOperations occupancyOps;
    @Mock
    private IndexOperations reservationOps;

    @Test
    void ensureIndexes_createsUniqueOccupancyAndReservationLookup() {
        when(mongoTemplate.indexOps(BookslotOccupancyIndexInitializer.OCCUPANCY_COLLECTION))
                .thenReturn(occupancyOps);
        when(mongoTemplate.indexOps(BookslotOccupancyIndexInitializer.RESERVATION_COLLECTION))
                .thenReturn(reservationOps);

        new BookslotOccupancyIndexInitializer(mongoTemplate).ensureIndexes();

        ArgumentCaptor<Index> occupancyCap = ArgumentCaptor.forClass(Index.class);
        verify(occupancyOps).ensureIndex(occupancyCap.capture());
        Document occupancyKeys = occupancyCap.getValue().getIndexKeys();
        Document occupancyOpts = occupancyCap.getValue().getIndexOptions();
        assertEquals(Integer.valueOf(1), occupancyKeys.getInteger("workspaceId"));
        assertEquals(Integer.valueOf(1), occupancyKeys.getInteger("slotStart"));
        assertEquals("workspace_slot_unique", occupancyOpts.getString("name"));
        assertEquals(Boolean.TRUE, occupancyOpts.getBoolean("unique"));

        ArgumentCaptor<Index> reservationCap = ArgumentCaptor.forClass(Index.class);
        verify(reservationOps, times(2)).ensureIndex(reservationCap.capture());
        Index lookupIndex = indexNamed(reservationCap.getAllValues(), "workspace_startsAt");
        Document reservationKeys = lookupIndex.getIndexKeys();
        Document reservationOpts = lookupIndex.getIndexOptions();
        assertEquals(Integer.valueOf(1), reservationKeys.getInteger("workspaceId"));
        assertEquals(Integer.valueOf(1), reservationKeys.getInteger("startsAt"));
        assertNotEquals(Boolean.TRUE, reservationOpts.getBoolean("unique"));

        Index externalEventIndex = indexNamed(reservationCap.getAllValues(), "workspace_external_event");
        Document externalKeys = externalEventIndex.getIndexKeys();
        Document externalOpts = externalEventIndex.getIndexOptions();
        assertEquals(Integer.valueOf(1), externalKeys.getInteger("workspaceId"));
        assertEquals(Integer.valueOf(1), externalKeys.getInteger("externalSource"));
        assertEquals(Integer.valueOf(1), externalKeys.getInteger("externalEventUid"));
        assertEquals(Integer.valueOf(1), externalKeys.getInteger("startsAt"));
        assertEquals("workspace_external_event", externalOpts.getString("name"));
        assertEquals(Boolean.TRUE, externalOpts.getBoolean("unique"));
        Document expectedPartialFilter = Document.parse("{ 'externalEventUid': { $type: 'string' } }");
        assertEquals(expectedPartialFilter, externalOpts.get("partialFilterExpression"));

        verify(occupancyOps, times(1)).ensureIndex(any());
        verify(reservationOps, times(2)).ensureIndex(any());
    }

    private static Index indexNamed(List<Index> indexes, String name) {
        return indexes.stream()
                .filter(index -> name.equals(index.getIndexOptions().getString("name")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("missing index " + name));
    }

    @Test
    void ensureIndexes_doesNotCrashWhenMongoRejectsOccupancyIndex() {
        when(mongoTemplate.indexOps(BookslotOccupancyIndexInitializer.OCCUPANCY_COLLECTION))
                .thenReturn(occupancyOps);
        when(mongoTemplate.indexOps(BookslotOccupancyIndexInitializer.RESERVATION_COLLECTION))
                .thenReturn(reservationOps);
        when(occupancyOps.ensureIndex(any())).thenThrow(new RuntimeException("index exists"));

        assertDoesNotThrow(() -> new BookslotOccupancyIndexInitializer(mongoTemplate).ensureIndexes());
    }

    @Test
    void ensureIndexes_failsStartupWhenExternalEventIndexRejected() {
        when(mongoTemplate.indexOps(BookslotOccupancyIndexInitializer.OCCUPANCY_COLLECTION))
                .thenReturn(occupancyOps);
        when(mongoTemplate.indexOps(BookslotOccupancyIndexInitializer.RESERVATION_COLLECTION))
                .thenReturn(reservationOps);
        when(reservationOps.ensureIndex(any()))
                .thenReturn("workspace_startsAt")
                .thenThrow(new RuntimeException("duplicate keys"));

        assertThrows(RuntimeException.class,
                () -> new BookslotOccupancyIndexInitializer(mongoTemplate).ensureIndexes());
    }
}
