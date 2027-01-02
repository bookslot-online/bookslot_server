package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotSlotOccupancyTick;
import com.panasiuk.pidkati.repository.bookslot.BookslotSlotOccupancyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SlotOccupancyWriterTest {

    private static final Instant START = Instant.parse("2026-12-17T12:00:00Z");
    private static final Instant SECOND = Instant.parse("2026-12-17T12:15:00Z");

    @Mock
    private BookslotSlotOccupancyRepository occupancyRepository;

    private SlotOccupancyWriter writer;

    @BeforeEach
    void setUp() {
        writer = new SlotOccupancyWriter(occupancyRepository);
    }

    @Test
    void occupyFreeTicks_savesOnlyUnoccupiedTick_andExclusiveThrowsOnDuplicate() {
        when(occupancyRepository.existsByWorkspaceIdAndSlotStart("ws_1", START)).thenReturn(true);
        when(occupancyRepository.existsByWorkspaceIdAndSlotStart("ws_1", SECOND)).thenReturn(false);

        writer.occupyFreeTicks("ws_1", "rsv_busy", START, 30);

        verify(occupancyRepository).deleteByReservationId("rsv_busy");
        ArgumentCaptor<BookslotSlotOccupancyTick> saved = ArgumentCaptor.forClass(BookslotSlotOccupancyTick.class);
        verify(occupancyRepository).save(saved.capture());
        assertEquals(SECOND, saved.getValue().getSlotStart());
        assertEquals("ws_1", saved.getValue().getWorkspaceId());
        assertEquals("rsv_busy", saved.getValue().getReservationId());
        assertTrue(saved.getValue().getId().startsWith("occ_"));
        verify(occupancyRepository, never()).saveAll(any());

        when(occupancyRepository.saveAll(any())).thenThrow(new DuplicateKeyException("dup"));
        var ex = assertThrows(ResponseStatusException.class,
                () -> writer.occupyExclusive("ws_1", "rsv_visit", START, 30, 0));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("slot_conflict", ex.getReason());
        verify(occupancyRepository).deleteByReservationId("rsv_visit");
    }

    @Test
    void occupyFreeTicks_skipsTickWhenSaveHitsDuplicateKey() {
        when(occupancyRepository.existsByWorkspaceIdAndSlotStart("ws_1", START)).thenReturn(false);
        when(occupancyRepository.existsByWorkspaceIdAndSlotStart("ws_1", SECOND)).thenReturn(false);
        when(occupancyRepository.save(any(BookslotSlotOccupancyTick.class)))
                .thenThrow(new DuplicateKeyException("race"))
                .thenAnswer(inv -> inv.getArgument(0));

        writer.occupyFreeTicks("ws_1", "rsv_busy", START, 30);

        ArgumentCaptor<BookslotSlotOccupancyTick> saved = ArgumentCaptor.forClass(BookslotSlotOccupancyTick.class);
        verify(occupancyRepository, times(2)).save(saved.capture());
        assertEquals(SECOND, saved.getAllValues().get(1).getSlotStart());
    }
}
