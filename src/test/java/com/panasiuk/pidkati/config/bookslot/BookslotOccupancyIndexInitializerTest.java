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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
        verify(reservationOps).ensureIndex(reservationCap.capture());
        Document reservationKeys = reservationCap.getValue().getIndexKeys();
        Document reservationOpts = reservationCap.getValue().getIndexOptions();
        assertEquals(Integer.valueOf(1), reservationKeys.getInteger("workspaceId"));
        assertEquals(Integer.valueOf(1), reservationKeys.getInteger("startsAt"));
        assertNotEquals(Boolean.TRUE, reservationOpts.getBoolean("unique"));

        verify(occupancyOps, times(1)).ensureIndex(any());
        verify(reservationOps, times(1)).ensureIndex(any());
    }

    @Test
    void ensureIndexes_doesNotCrashWhenMongoRejectsIndex() {
        when(mongoTemplate.indexOps(BookslotOccupancyIndexInitializer.OCCUPANCY_COLLECTION))
                .thenReturn(occupancyOps);
        when(mongoTemplate.indexOps(BookslotOccupancyIndexInitializer.RESERVATION_COLLECTION))
                .thenReturn(reservationOps);
        when(occupancyOps.ensureIndex(any())).thenThrow(new RuntimeException("index exists"));

        assertDoesNotThrow(() -> new BookslotOccupancyIndexInitializer(mongoTemplate).ensureIndexes());
    }
}
