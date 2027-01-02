package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.BookslotStatisticsSummaryDto;
import com.panasiuk.pidkati.service.bookslot.BookslotStatisticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotAdminStatisticsRestControllerTest {
    @Mock BookslotStatisticsService statisticsService;
    BookslotAdminStatisticsRestController controller;

    @BeforeEach
    void setUp() {
        controller = new BookslotAdminStatisticsRestController(statisticsService);
    }

    @Test
    void getStatistics_delegates() {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2027-01-01T00:00:00Z");
        BookslotStatisticsSummaryDto dto = new BookslotStatisticsSummaryDto();
        when(statisticsService.summarize("ws", from, to)).thenReturn(dto);
        assertEquals(dto, controller.getStatistics("ws", from, to));
    }

    @Test
    void export_passesStatus() {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2027-01-01T00:00:00Z");
        when(statisticsService.exportRows("ws", from, to, "PENDING")).thenReturn(List.of());
        assertEquals(List.of(), controller.exportStatistics("ws", from, to, "PENDING"));
    }
}
