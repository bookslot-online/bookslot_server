package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.BookslotStatisticsDayDto;
import com.panasiuk.pidkati.dto.bookslot.BookslotStatisticsExportRowDto;
import com.panasiuk.pidkati.dto.bookslot.BookslotStatisticsRevenueDto;
import com.panasiuk.pidkati.dto.bookslot.BookslotStatisticsServiceRowDto;
import com.panasiuk.pidkati.dto.bookslot.BookslotStatisticsSummaryDto;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class BookslotStatisticsService {

    static final String ILLEGAL_RANGE = "illegal_range";
    static final String ILLEGAL_STATUS = "illegal_status";
    static final String WORKSPACE_NOT_FOUND = "workspace_not_found";
    static final String UNKNOWN_TREATMENT_ID = "unknown";
    static final String FALLBACK_CURRENCY = "XXX";
    static final String ENGLISH_LOCALE = "en";
    static final String ALL_STATUSES = "ALL";
    static final String UTC_ZONE = "UTC";
    static final String GROUP_KEY_SEPARATOR = "\0";
    static final Duration MAX_RANGE = Duration.ofDays(366);
    static final DateTimeFormatter LOCAL_TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final BookslotReservationRepository reservationRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;

    public BookslotStatisticsSummaryDto summarize(String workspaceId, Instant from, Instant to) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        validateRange(from, to);
        BookslotWorkspace workspace = loadWorkspace(workspaceId);
        ZoneId zone = resolveZone(workspace.getIanaTimeZone());
        List<BookslotReservation> visits = loadRange(workspaceId, from, to).stream()
                .filter(this::isVisit)
                .toList();
        return buildSummary(workspace, zone, from, to, visits);
    }

    public List<BookslotStatisticsExportRowDto> exportRows(
            String workspaceId, Instant from, Instant to, String statusFilter) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        validateRange(from, to);
        BookslotWorkspace workspace = loadWorkspace(workspaceId);
        ZoneId zone = resolveZone(workspace.getIanaTimeZone());
        BookslotReservationStatus status = parseExportStatus(statusFilter);
        return loadRange(workspaceId, from, to).stream()
                .filter(reservation -> includeInExport(reservation, status))
                .sorted(exportOrder())
                .map(reservation -> toExportRow(reservation, zone, workspace))
                .toList();
    }

    void validateRange(Instant from, Instant to) {
        boolean illegal = from == null
                || to == null
                || !from.isBefore(to)
                || Duration.between(from, to).compareTo(MAX_RANGE) > 0;
        if (illegal) {
            throw new IllegalArgumentException(ILLEGAL_RANGE);
        }
    }

    int percent(int numerator, int denominator) {
        if (denominator == 0) {
            return 0;
        }
        return (int) Math.round(numerator * 100.0 / denominator);
    }

    String pickTitle(ReservationTreatmentSnapshot snapshot, String contentSourceLocale) {
        if (snapshot == null || snapshot.getTitlesByLocale() == null) {
            return "";
        }
        Map<String, String> titles = snapshot.getTitlesByLocale();
        if (StringUtils.isNotBlank(contentSourceLocale) && StringUtils.isNotBlank(titles.get(contentSourceLocale))) {
            return titles.get(contentSourceLocale);
        }
        if (StringUtils.isNotBlank(titles.get(ENGLISH_LOCALE))) {
            return titles.get(ENGLISH_LOCALE);
        }
        return titles.values().stream().filter(StringUtils::isNotBlank).findFirst().orElse("");
    }

    int weekdayIndex(Instant startsAt, ZoneId zone) {
        return startsAt.atZone(zone).getDayOfWeek().getValue() - 1;
    }

    boolean isVisit(BookslotReservation reservation) {
        return reservation.getStatus() != BookslotReservationStatus.BLOCKED;
    }

    boolean isReturningPatron(String workspaceId, BookslotReservation reservation, Instant from) {
        if (StringUtils.isNotBlank(reservation.getPatronId())) {
            return hasPriorConfirmedPatron(workspaceId, reservation.getPatronId(), from);
        }
        if (StringUtils.isNotBlank(reservation.getGuestPhone())) {
            return hasPriorConfirmedPhone(workspaceId, reservation.getGuestPhone(), from);
        }
        return false;
    }

    private BookslotStatisticsSummaryDto buildSummary(
            BookslotWorkspace workspace,
            ZoneId zone,
            Instant from,
            Instant to,
            List<BookslotReservation> visits) {
        StatusCounts counts = countStatuses(visits);
        List<BookslotReservation> confirmed = visits.stream()
                .filter(reservation -> reservation.getStatus() == BookslotReservationStatus.CONFIRMED)
                .toList();
        PatronCounts patrons = countPatrons(workspace.getId(), confirmed, from);
        return new BookslotStatisticsSummaryDto()
                .setFrom(from.toString())
                .setTo(to.toString())
                .setTimezone(zone.getId())
                .setVisitCount(visits.size())
                .setPendingCount(counts.pending)
                .setConfirmedCount(counts.confirmed)
                .setCancelledCount(counts.cancelled)
                .setNoShowCount(counts.noShow)
                .setNoShowPercent(percent(counts.noShow, counts.confirmed + counts.noShow))
                .setCancellationPercent(percent(counts.cancelled, counts.confirmed + counts.cancelled + counts.noShow))
                .setRevenueByCurrency(revenueByCurrency(confirmed, workspace.getDefaultCurrency()))
                .setBookedMinutesConfirmed(bookedMinutes(confirmed))
                .setNewPatronCount(patrons.newCount)
                .setReturningPatronCount(patrons.returningCount)
                .setByService(byService(confirmed, workspace))
                .setByWeekday(byWeekday(confirmed, zone))
                .setByDay(byDay(confirmed, zone))
                .setByDayCurrency(singleConfirmedCurrency(confirmed, workspace.getDefaultCurrency()));
    }

    private StatusCounts countStatuses(List<BookslotReservation> visits) {
        StatusCounts counts = new StatusCounts();
        for (BookslotReservation visit : visits) {
            if (visit.getStatus() == BookslotReservationStatus.PENDING) {
                counts.pending++;
            } else if (visit.getStatus() == BookslotReservationStatus.CONFIRMED) {
                counts.confirmed++;
            } else if (visit.getStatus() == BookslotReservationStatus.CANCELLED) {
                counts.cancelled++;
            } else if (visit.getStatus() == BookslotReservationStatus.NO_SHOW) {
                counts.noShow++;
            }
        }
        return counts;
    }

    private PatronCounts countPatrons(String workspaceId, List<BookslotReservation> confirmed, Instant from) {
        Set<String> patronIds = new LinkedHashSet<>();
        Set<String> guestPhones = new LinkedHashSet<>();
        int anonymousNew = 0;
        for (BookslotReservation reservation : confirmed) {
            if (StringUtils.isNotBlank(reservation.getPatronId())) {
                patronIds.add(reservation.getPatronId());
            } else if (StringUtils.isNotBlank(reservation.getGuestPhone())) {
                guestPhones.add(reservation.getGuestPhone());
            } else {
                anonymousNew++;
            }
        }
        PatronCounts counts = new PatronCounts();
        counts.newCount = anonymousNew;
        for (String patronId : patronIds) {
            if (hasPriorConfirmedPatron(workspaceId, patronId, from)) {
                counts.returningCount++;
            } else {
                counts.newCount++;
            }
        }
        for (String guestPhone : guestPhones) {
            if (hasPriorConfirmedPhone(workspaceId, guestPhone, from)) {
                counts.returningCount++;
            } else {
                counts.newCount++;
            }
        }
        return counts;
    }

    private boolean hasPriorConfirmedPatron(String workspaceId, String patronId, Instant from) {
        return reservationRepository.existsByWorkspaceIdAndPatronIdAndStatusAndStartsAtLessThan(
                workspaceId, patronId, BookslotReservationStatus.CONFIRMED, from);
    }

    private boolean hasPriorConfirmedPhone(String workspaceId, String guestPhone, Instant from) {
        return reservationRepository.existsByWorkspaceIdAndGuestPhoneAndStatusAndStartsAtLessThan(
                workspaceId, guestPhone, BookslotReservationStatus.CONFIRMED, from);
    }

    private List<BookslotStatisticsRevenueDto> revenueByCurrency(
            List<BookslotReservation> confirmed, String defaultCurrency) {
        Map<String, CurrencyAgg> byCurrency = new TreeMap<>();
        for (BookslotReservation reservation : confirmed) {
            String currency = resolveCurrency(reservation.getTreatmentSnapshot(), defaultCurrency);
            CurrencyAgg agg = byCurrency.computeIfAbsent(currency, CurrencyAgg::new);
            agg.count++;
            agg.revenue += snapshotPrice(reservation.getTreatmentSnapshot());
        }
        List<BookslotStatisticsRevenueDto> rows = new ArrayList<>();
        for (CurrencyAgg agg : byCurrency.values()) {
            rows.add(agg.toDto());
        }
        return rows;
    }

    private int bookedMinutes(List<BookslotReservation> confirmed) {
        int minutes = 0;
        for (BookslotReservation reservation : confirmed) {
            minutes += snapshotMinutes(reservation.getTreatmentSnapshot());
        }
        return minutes;
    }

    private List<BookslotStatisticsServiceRowDto> byService(
            List<BookslotReservation> confirmed, BookslotWorkspace workspace) {
        Map<String, ServiceAgg> grouped = new LinkedHashMap<>();
        for (BookslotReservation reservation : confirmed) {
            ReservationTreatmentSnapshot snapshot = reservation.getTreatmentSnapshot();
            String treatmentId = resolveTreatmentId(snapshot);
            String currency = resolveCurrency(snapshot, workspace.getDefaultCurrency());
            String key = treatmentId + GROUP_KEY_SEPARATOR + currency;
            ServiceAgg agg = grouped.computeIfAbsent(key, ignored -> new ServiceAgg(
                    treatmentId, pickTitle(snapshot, workspace.getContentSourceLocale()), currency));
            agg.count++;
            agg.revenue += snapshotPrice(snapshot);
        }
        return grouped.values().stream()
                .map(ServiceAgg::toDto)
                .sorted(Comparator.comparing(BookslotStatisticsServiceRowDto::getConfirmedRevenueMinor).reversed()
                        .thenComparing(BookslotStatisticsServiceRowDto::getTitle)
                        .thenComparing(BookslotStatisticsServiceRowDto::getCurrency))
                .toList();
    }

    private List<Integer> byWeekday(List<BookslotReservation> confirmed, ZoneId zone) {
        int[] buckets = new int[7];
        for (BookslotReservation reservation : confirmed) {
            if (reservation.getStartsAt() == null) {
                continue;
            }
            buckets[weekdayIndex(reservation.getStartsAt(), zone)]++;
        }
        List<Integer> boxed = new ArrayList<>(7);
        for (int bucket : buckets) {
            boxed.add(bucket);
        }
        return boxed;
    }

    private List<BookslotStatisticsDayDto> byDay(List<BookslotReservation> confirmed, ZoneId zone) {
        Map<String, DayAgg> byDate = new TreeMap<>();
        for (BookslotReservation reservation : confirmed) {
            if (reservation.getStartsAt() == null) {
                continue;
            }
            String date = reservation.getStartsAt().atZone(zone).toLocalDate().toString();
            DayAgg agg = byDate.computeIfAbsent(date, DayAgg::new);
            agg.count++;
            agg.revenue += snapshotPrice(reservation.getTreatmentSnapshot());
        }
        List<BookslotStatisticsDayDto> rows = new ArrayList<>();
        for (DayAgg agg : byDate.values()) {
            rows.add(agg.toDto());
        }
        return rows;
    }

    private String singleConfirmedCurrency(List<BookslotReservation> confirmed, String defaultCurrency) {
        Set<String> currencies = new LinkedHashSet<>();
        for (BookslotReservation reservation : confirmed) {
            currencies.add(resolveCurrency(reservation.getTreatmentSnapshot(), defaultCurrency));
        }
        if (currencies.size() != 1) {
            return null;
        }
        return currencies.iterator().next();
    }

    private BookslotWorkspace loadWorkspace(String workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, WORKSPACE_NOT_FOUND));
    }

    private ZoneId resolveZone(String ianaTimeZone) {
        if (StringUtils.isBlank(ianaTimeZone)) {
            return ZoneId.of(UTC_ZONE);
        }
        try {
            return ZoneId.of(ianaTimeZone);
        } catch (DateTimeException ex) {
            return ZoneId.of(UTC_ZONE);
        }
    }

    private List<BookslotReservation> loadRange(String workspaceId, Instant from, Instant to) {
        return reservationRepository
                .findByWorkspaceIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
                        workspaceId, from, to);
    }

    private BookslotReservationStatus parseExportStatus(String statusFilter) {
        if (StringUtils.isBlank(statusFilter) || ALL_STATUSES.equals(statusFilter)) {
            return null;
        }
        try {
            return BookslotReservationStatus.valueOf(statusFilter);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(ILLEGAL_STATUS);
        }
    }

    private boolean includeInExport(BookslotReservation reservation, BookslotReservationStatus filter) {
        if (filter == BookslotReservationStatus.BLOCKED) {
            return false;
        }
        if (reservation.getStatus() == BookslotReservationStatus.BLOCKED) {
            return false;
        }
        return filter == null || reservation.getStatus() == filter;
    }

    private Comparator<BookslotReservation> exportOrder() {
        return Comparator.comparing(BookslotReservation::getStartsAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(reservation -> blankToEmpty(reservation.getId()));
    }

    private BookslotStatisticsExportRowDto toExportRow(
            BookslotReservation reservation, ZoneId zone, BookslotWorkspace workspace) {
        ReservationTreatmentSnapshot snapshot = reservation.getTreatmentSnapshot();
        LocalDateTime local = reservation.getStartsAt() == null
                ? null
                : reservation.getStartsAt().atZone(zone).toLocalDateTime();
        return new BookslotStatisticsExportRowDto()
                .setId(blankToEmpty(reservation.getId()))
                .setStartsAt(reservation.getStartsAt() == null ? "" : reservation.getStartsAt().toString())
                .setLocalDate(local == null ? "" : local.toLocalDate().toString())
                .setLocalTime(local == null ? "" : LOCAL_TIME.format(local))
                .setStatus(reservation.getStatus() == null ? "" : reservation.getStatus().name())
                .setGuestGivenName(blankToEmpty(reservation.getGuestGivenName()))
                .setGuestFamilyName(blankToEmpty(reservation.getGuestFamilyName()))
                .setGuestPhone(blankToEmpty(reservation.getGuestPhone()))
                .setTreatmentTitle(pickTitle(snapshot, workspace.getContentSourceLocale()))
                .setTreatmentId(snapshot == null ? "" : blankToEmpty(snapshot.getTreatmentId()))
                .setDurationMinutes(snapshotMinutes(snapshot))
                .setPriceMinorUnits(snapshotPrice(snapshot))
                .setCurrency(resolveCurrency(snapshot, workspace.getDefaultCurrency()));
    }

    String resolveCurrency(ReservationTreatmentSnapshot snapshot, String defaultCurrency) {
        if (snapshot != null && StringUtils.isNotBlank(snapshot.getCurrency())) {
            return snapshot.getCurrency();
        }
        return StringUtils.isNotBlank(defaultCurrency) ? defaultCurrency : FALLBACK_CURRENCY;
    }

    String resolveTreatmentId(ReservationTreatmentSnapshot snapshot) {
        if (snapshot == null || StringUtils.isBlank(snapshot.getTreatmentId())) {
            return UNKNOWN_TREATMENT_ID;
        }
        return snapshot.getTreatmentId();
    }

    private long snapshotPrice(ReservationTreatmentSnapshot snapshot) {
        return snapshot == null ? 0 : snapshot.getPriceMinorUnits();
    }

    private int snapshotMinutes(ReservationTreatmentSnapshot snapshot) {
        return snapshot == null ? 0 : snapshot.getDurationMinutes();
    }

    private String blankToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static final class StatusCounts {
        int pending;
        int confirmed;
        int cancelled;
        int noShow;
    }

    private static final class PatronCounts {
        int newCount;
        int returningCount;
    }

    private static final class CurrencyAgg {
        final String currency;
        int count;
        long revenue;

        CurrencyAgg(String currency) {
            this.currency = currency;
        }

        BookslotStatisticsRevenueDto toDto() {
            long average = count == 0 ? 0 : Math.round(revenue / (double) count);
            return new BookslotStatisticsRevenueDto()
                    .setCurrency(currency)
                    .setConfirmedRevenueMinor(revenue)
                    .setConfirmedCount(count)
                    .setAverageTicketMinor(average);
        }
    }

    private static final class ServiceAgg {
        final String treatmentId;
        final String title;
        final String currency;
        int count;
        long revenue;

        ServiceAgg(String treatmentId, String title, String currency) {
            this.treatmentId = treatmentId;
            this.title = title;
            this.currency = currency;
        }

        BookslotStatisticsServiceRowDto toDto() {
            return new BookslotStatisticsServiceRowDto()
                    .setTreatmentId(treatmentId)
                    .setTitle(title)
                    .setConfirmedCount(count)
                    .setConfirmedRevenueMinor(revenue)
                    .setCurrency(currency);
        }
    }

    private static final class DayAgg {
        final String date;
        int count;
        long revenue;

        DayAgg(String date) {
            this.date = date;
        }

        BookslotStatisticsDayDto toDto() {
            return new BookslotStatisticsDayDto()
                    .setDate(date)
                    .setConfirmedCount(count)
                    .setConfirmedRevenueMinor(revenue);
        }
    }
}
