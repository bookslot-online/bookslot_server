package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.BookslotStatisticsSummaryDto;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotStatisticsServiceTest {

    @Mock BookslotReservationRepository reservationRepository;
    @Mock BookslotWorkspaceRepository workspaceRepository;
    @Mock BookslotWorkspaceGuard workspaceGuard;

    BookslotStatisticsService service;

    static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
    static final Instant TO = Instant.parse("2027-01-01T00:00:00Z");

    @BeforeEach
    void setUp() {
        service = new BookslotStatisticsService(reservationRepository, workspaceRepository, workspaceGuard);
    }

    @Test
    void summarize_invokesGuardBeforeRepository() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace("Europe/Kyiv", "UAH")));
        when(reservationRepository.findByWorkspaceIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
                "ws", FROM, TO)).thenReturn(List.of());
        service.summarize("ws", FROM, TO);
        InOrder order = inOrder(workspaceGuard, reservationRepository);
        order.verify(workspaceGuard).assertCanAccessWorkspace("ws");
        order.verify(reservationRepository)
                .findByWorkspaceIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc("ws", FROM, TO);
    }

    @Test
    void summarize_rejectsInvertedOrTooLongRange() {
        IllegalArgumentException inverted = assertThrows(IllegalArgumentException.class,
                () -> service.summarize("ws", TO, FROM));
        assertEquals("illegal_range", inverted.getMessage());
        Instant tooLongTo = FROM.plus(367, ChronoUnit.DAYS);
        IllegalArgumentException tooLong = assertThrows(IllegalArgumentException.class,
                () -> service.summarize("ws", FROM, tooLongTo));
        assertEquals("illegal_range", tooLong.getMessage());
        verify(reservationRepository, never())
                .findByWorkspaceIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(any(), any(), any());
    }

    @Test
    void summarize_excludesBlockedFromVisitCount() {
        stubWorkspaceAndRows(List.of(
                row("a", BookslotReservationStatus.CONFIRMED, FROM.plusSeconds(3600), "p1", "+1", 1000, "UAH", 60, "en", "Cut"),
                row("b", BookslotReservationStatus.BLOCKED, FROM.plusSeconds(7200), null, null, 0, "UAH", 30, "en", "Block")
        ));
        BookslotStatisticsSummaryDto dto = service.summarize("ws", FROM, TO);
        assertEquals(1, dto.getVisitCount());
        assertEquals(1, dto.getConfirmedCount());
        assertEquals(0, dto.getPendingCount());
    }

    @Test
    void summarize_computesPercentsAndReturningPatrons() {
        BookslotReservation confirmedNew = row("n", BookslotReservationStatus.CONFIRMED, FROM.plusSeconds(10), "p-new", null, 5000, "UAH", 30, "uk", "A");
        BookslotReservation confirmedRet = row("r", BookslotReservationStatus.CONFIRMED, FROM.plusSeconds(20), "p-old", null, 5000, "UAH", 30, "uk", "A");
        BookslotReservation phoneRet = row("ph", BookslotReservationStatus.CONFIRMED, FROM.plusSeconds(30), null, "+38099", 5000, "UAH", 30, "uk", "A");
        BookslotReservation noShow = row("ns", BookslotReservationStatus.NO_SHOW, FROM.plusSeconds(40), "p-ns", null, 5000, "UAH", 30, "uk", "A");
        BookslotReservation cancelled = row("c", BookslotReservationStatus.CANCELLED, FROM.plusSeconds(50), "p-c", null, 5000, "UAH", 30, "uk", "A");
        stubWorkspaceAndRows(List.of(confirmedNew, confirmedRet, phoneRet, noShow, cancelled));
        when(reservationRepository.existsByWorkspaceIdAndPatronIdAndStatusAndStartsAtLessThan(
                eq("ws"), eq("p-old"), eq(BookslotReservationStatus.CONFIRMED), eq(FROM))).thenReturn(true);
        when(reservationRepository.existsByWorkspaceIdAndPatronIdAndStatusAndStartsAtLessThan(
                eq("ws"), eq("p-new"), eq(BookslotReservationStatus.CONFIRMED), eq(FROM))).thenReturn(false);
        when(reservationRepository.existsByWorkspaceIdAndGuestPhoneAndStatusAndStartsAtLessThan(
                eq("ws"), eq("+38099"), eq(BookslotReservationStatus.CONFIRMED), eq(FROM))).thenReturn(true);
        BookslotStatisticsSummaryDto dto = service.summarize("ws", FROM, TO);
        assertEquals(5, dto.getVisitCount());
        assertEquals(3, dto.getConfirmedCount());
        assertEquals(1, dto.getNoShowCount());
        assertEquals(1, dto.getCancelledCount());
        assertEquals(25, dto.getNoShowPercent()); // 1 / (3+1)
        assertEquals(20, dto.getCancellationPercent()); // 1 / (3+1+1)
        assertEquals(1, dto.getNewPatronCount());
        assertEquals(2, dto.getReturningPatronCount());
        assertEquals(90, dto.getBookedMinutesConfirmed());
        assertEquals("UAH", dto.getByDayCurrency());
        assertEquals(7, dto.getByWeekday().size());
    }

    @Test
    void summarize_mixedCurrenciesNullByDayCurrency() {
        stubWorkspaceAndRows(List.of(
                row("a", BookslotReservationStatus.CONFIRMED, FROM.plusSeconds(10), "p1", null, 100, "UAH", 10, "en", "A"),
                row("b", BookslotReservationStatus.CONFIRMED, FROM.plusSeconds(20), "p2", null, 200, "EUR", 10, "en", "B")
        ));
        BookslotStatisticsSummaryDto dto = service.summarize("ws", FROM, TO);
        assertNull(dto.getByDayCurrency());
        assertEquals(2, dto.getRevenueByCurrency().size());
        assertEquals(2, dto.getByService().size());
    }

    @Test
    void exportRows_omitsBlockedAndMapsLocalFields() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace("UTC", "UAH")));
        when(reservationRepository.findByWorkspaceIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
                "ws", FROM, TO)).thenReturn(List.of(
                row("a", BookslotReservationStatus.CONFIRMED, Instant.parse("2026-12-02T10:00:00Z"), "p", "+1", 45000, "UAH", 60, "en", "Cut"),
                row("b", BookslotReservationStatus.BLOCKED, Instant.parse("2026-12-02T11:00:00Z"), null, null, 0, "UAH", 30, "en", "X")
        ));
        var rows = service.exportRows("ws", FROM, TO, null);
        assertEquals(1, rows.size());
        assertEquals("a", rows.get(0).getId());
        assertEquals("2026-12-02", rows.get(0).getLocalDate());
        assertEquals("10:00", rows.get(0).getLocalTime());
        assertEquals("CONFIRMED", rows.get(0).getStatus());
        assertEquals("Cut", rows.get(0).getTreatmentTitle());
    }

    @Test
    void exportRows_statusPendingExcludesOthers() {
        stubWorkspaceAndRows(List.of(
                row("a", BookslotReservationStatus.PENDING, FROM.plusSeconds(10), "p", "+1", 1, "UAH", 10, "en", "A"),
                row("b", BookslotReservationStatus.CONFIRMED, FROM.plusSeconds(20), "p", "+1", 1, "UAH", 10, "en", "A")
        ));
        assertEquals(1, service.exportRows("ws", FROM, TO, "PENDING").size());
        assertTrue(service.exportRows("ws", FROM, TO, "BLOCKED").isEmpty());
        IllegalArgumentException bad = assertThrows(IllegalArgumentException.class,
                () -> service.exportRows("ws", FROM, TO, "NOPE"));
        assertEquals("illegal_status", bad.getMessage());
    }

    @Test
    void summarize_missingWorkspace_404() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.summarize("ws", FROM, TO));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("workspace_not_found", ex.getReason());
    }

    private void stubWorkspaceAndRows(List<BookslotReservation> rows) {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace("UTC", "UAH")));
        when(reservationRepository.findByWorkspaceIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
                "ws", FROM, TO)).thenReturn(rows);
    }

    private static BookslotWorkspace workspace(String tz, String currency) {
        return new BookslotWorkspace()
                .setId("ws")
                .setIanaTimeZone(tz)
                .setDefaultCurrency(currency)
                .setContentSourceLocale("uk");
    }

    private static BookslotReservation row(
            String id, BookslotReservationStatus status, Instant startsAt,
            String patronId, String phone, long price, String currency, int minutes,
            String titleLocale, String title) {
        Map<String, String> titles = new LinkedHashMap<>();
        titles.put(titleLocale, title);
        return new BookslotReservation()
                .setId(id)
                .setWorkspaceId("ws")
                .setStatus(status)
                .setStartsAt(startsAt)
                .setPatronId(patronId)
                .setGuestPhone(phone)
                .setGuestGivenName("Olena")
                .setGuestFamilyName("Koval")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setTreatmentId("t1")
                        .setTitlesByLocale(titles)
                        .setPriceMinorUnits(price)
                        .setCurrency(currency)
                        .setDurationMinutes(minutes));
    }
}
