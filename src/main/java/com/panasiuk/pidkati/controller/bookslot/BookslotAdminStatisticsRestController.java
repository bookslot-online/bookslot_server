package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.BookslotStatisticsExportRowDto;
import com.panasiuk.pidkati.dto.bookslot.BookslotStatisticsSummaryDto;
import com.panasiuk.pidkati.service.bookslot.BookslotStatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/bookslot/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminStatisticsRestController {

    private final BookslotStatisticsService statisticsService;

    @GetMapping("/statistics")
    public BookslotStatisticsSummaryDto getStatistics(
            @RequestParam String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return statisticsService.summarize(workspaceId, from, to);
    }

    @GetMapping("/statistics/export")
    public List<BookslotStatisticsExportRowDto> exportStatistics(
            @RequestParam String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String status) {
        return statisticsService.exportRows(workspaceId, from, to, status);
    }
}
