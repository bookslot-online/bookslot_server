package com.panasiuk.pidkati.service.bookslot.calendar;

import org.apache.commons.lang3.StringUtils;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class RecurrenceExpander {

    public record Occurrence(Instant start, Instant end) {
    }

    private static final int MAX_OCCURRENCES = 500;
    private static final Duration MIN_DURATION = Duration.ofMinutes(1);
    private static final String FREQ_DAILY = "DAILY";
    private static final String FREQ_WEEKLY = "WEEKLY";
    private static final DateTimeFormatter ICS_DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final DateTimeFormatter ICS_DATE_TIME_UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC);

    private RecurrenceExpander() {
    }

    public static List<Occurrence> expand(ParsedIcsEvent event, Instant windowStart, Instant windowEnd) {
        if (event == null || event.dtStart() == null || windowStart == null || windowEnd == null) {
            return List.of();
        }
        Duration duration = durationOf(event);
        if (StringUtils.isBlank(event.rrule())) {
            return singleIfOverlaps(event.dtStart(), duration, windowStart, windowEnd);
        }
        RecurrenceRule rule = RecurrenceRule.parse(event.rrule());
        if (rule == null) {
            return List.of();
        }
        return expandRule(event, rule, duration, windowStart, windowEnd);
    }

    private static Duration durationOf(ParsedIcsEvent event) {
        if (event.dtEnd() == null) {
            return MIN_DURATION;
        }
        Duration duration = Duration.between(event.dtStart(), event.dtEnd());
        if (duration.compareTo(MIN_DURATION) < 0) {
            return MIN_DURATION;
        }
        return duration;
    }

    private static List<Occurrence> singleIfOverlaps(
            Instant start, Duration duration, Instant windowStart, Instant windowEnd) {
        Occurrence occurrence = occurrence(start, duration);
        if (!overlaps(occurrence, windowStart, windowEnd)) {
            return List.of();
        }
        return List.of(occurrence);
    }

    private static List<Occurrence> expandRule(
            ParsedIcsEvent event,
            RecurrenceRule rule,
            Duration duration,
            Instant windowStart,
            Instant windowEnd) {
        List<Occurrence> items = new ArrayList<>();
        int generated = 0;
        OccurrenceCursor cursor = OccurrenceCursor.start(event.dtStart(), rule);
        while (cursor != null && items.size() < MAX_OCCURRENCES) {
            Instant start = cursor.start();
            if (rule.isAfterUntil(start)) {
                break;
            }
            generated++;
            if (rule.countReached(generated - 1)) {
                break;
            }
            if (!start.isBefore(windowEnd)) {
                break;
            }
            if (!isExcluded(start, event.exdates())) {
                Occurrence occurrence = occurrence(start, duration);
                if (overlaps(occurrence, windowStart, windowEnd)) {
                    items.add(occurrence);
                }
            }
            cursor = cursor.next(rule);
        }
        return List.copyOf(items);
    }

    private static Occurrence occurrence(Instant start, Duration duration) {
        return new Occurrence(start, start.plus(duration));
    }

    private static boolean overlaps(Occurrence occurrence, Instant windowStart, Instant windowEnd) {
        return occurrence.start().isBefore(windowEnd) && occurrence.end().isAfter(windowStart);
    }

    private static boolean isExcluded(Instant start, Set<String> exdates) {
        if (exdates == null || exdates.isEmpty()) {
            return false;
        }
        String dateToken = ICS_DATE.format(start.atZone(ZoneOffset.UTC).toLocalDate());
        String dateTimeToken = ICS_DATE_TIME_UTC.format(start);
        for (String raw : exdates) {
            if (StringUtils.isBlank(raw)) {
                continue;
            }
            if (raw.equals(dateToken) || raw.equals(dateTimeToken)) {
                return true;
            }
        }
        return false;
    }

    private record RecurrenceRule(String freq, int interval, Integer count, Instant untilInclusive, Set<DayOfWeek> byDays) {

        private static RecurrenceRule parse(String rrule) {
            RuleDraft draft = new RuleDraft();
            for (String part : rrule.split(";")) {
                applyPart(draft, part);
            }
            if (!FREQ_DAILY.equals(draft.freq) && !FREQ_WEEKLY.equals(draft.freq)) {
                return null;
            }
            return new RecurrenceRule(
                    draft.freq, Math.max(draft.interval, 1), draft.count, draft.until, Set.copyOf(draft.byDays));
        }

        private static void applyPart(RuleDraft draft, String part) {
            int equals = part.indexOf('=');
            if (equals < 1) {
                return;
            }
            String name = part.substring(0, equals).trim().toUpperCase(Locale.ROOT);
            String value = part.substring(equals + 1).trim();
            switch (name) {
                case "FREQ" -> draft.freq = value.toUpperCase(Locale.ROOT);
                case "INTERVAL" -> draft.interval = parsePositiveInt(value, 1);
                case "COUNT" -> draft.count = parseCount(value);
                case "UNTIL" -> draft.until = parseUntil(value);
                case "BYDAY" -> draft.byDays.addAll(parseByDays(value));
                default -> {
                }
            }
        }

        private boolean isAfterUntil(Instant start) {
            return untilInclusive != null && start.isAfter(untilInclusive);
        }

        private boolean countReached(int generatedBeforeThis) {
            return count != null && generatedBeforeThis >= count;
        }

        private static Integer parsePositiveInt(String value, Integer fallback) {
            try {
                int parsed = Integer.parseInt(value);
                if (parsed < 1) {
                    return fallback;
                }
                return parsed;
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }

        private static Integer parseCount(String value) {
            try {
                int parsed = Integer.parseInt(value);
                if (parsed < 0) {
                    return null;
                }
                return parsed;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        private static Instant parseUntil(String value) {
            try {
                if (value.length() == 8 && value.indexOf('T') < 0) {
                    LocalDate date = LocalDate.parse(value, ICS_DATE);
                    return date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().minusNanos(1);
                }
                return Instant.from(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmssX").parse(value));
            } catch (DateTimeParseException ignored) {
                return null;
            }
        }

        private static Set<DayOfWeek> parseByDays(String value) {
            EnumSet<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
            for (String token : value.split(",")) {
                DayOfWeek day = dayOfWeek(token.trim().toUpperCase(Locale.ROOT));
                if (day != null) {
                    days.add(day);
                }
            }
            return days;
        }

        private static DayOfWeek dayOfWeek(String token) {
            return switch (token) {
                case "MO" -> DayOfWeek.MONDAY;
                case "TU" -> DayOfWeek.TUESDAY;
                case "WE" -> DayOfWeek.WEDNESDAY;
                case "TH" -> DayOfWeek.THURSDAY;
                case "FR" -> DayOfWeek.FRIDAY;
                case "SA" -> DayOfWeek.SATURDAY;
                case "SU" -> DayOfWeek.SUNDAY;
                default -> null;
            };
        }
    }

    private static final class RuleDraft {
        private String freq;
        private int interval = 1;
        private Integer count;
        private Instant until;
        private final Set<DayOfWeek> byDays = EnumSet.noneOf(DayOfWeek.class);
    }

    private record OccurrenceCursor(Instant start, LocalDate weekStart, int weekOffset) {

        private static OccurrenceCursor start(Instant dtStart, RecurrenceRule rule) {
            if (FREQ_DAILY.equals(rule.freq())) {
                return new OccurrenceCursor(dtStart, null, 0);
            }
            LocalDate originDate = dtStart.atZone(ZoneOffset.UTC).toLocalDate();
            LocalDate originWeekStart = originDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            Instant first = firstWeeklyStart(dtStart, originWeekStart, rule);
            if (first == null) {
                return null;
            }
            LocalDate firstDate = first.atZone(ZoneOffset.UTC).toLocalDate();
            LocalDate firstWeekStart = firstDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            int calendarWeeks = (int) Duration.between(
                    originWeekStart.atStartOfDay(ZoneOffset.UTC),
                    firstWeekStart.atStartOfDay(ZoneOffset.UTC)).toDays() / 7;
            int weekOffset = calendarWeeks / Math.max(rule.interval(), 1);
            return new OccurrenceCursor(first, originWeekStart, weekOffset);
        }

        private OccurrenceCursor next(RecurrenceRule rule) {
            if (FREQ_DAILY.equals(rule.freq())) {
                return new OccurrenceCursor(start.plus(Duration.ofDays(rule.interval())), null, 0);
            }
            return nextWeekly(rule);
        }

        private OccurrenceCursor nextWeekly(RecurrenceRule rule) {
            LocalTime time = start.atZone(ZoneOffset.UTC).toLocalTime();
            LocalDate currentDate = start.atZone(ZoneOffset.UTC).toLocalDate();
            Set<DayOfWeek> days = weeklyDays(start, rule);
            LocalDate search = currentDate.plusDays(1);
            int offset = weekOffset;
            for (int safety = 0; safety < MAX_OCCURRENCES * 14; safety++) {
                LocalDate thisWeekStart = weekStart.plusWeeks((long) offset * rule.interval());
                LocalDate thisWeekEnd = thisWeekStart.plusDays(6);
                if (search.isAfter(thisWeekEnd)) {
                    offset++;
                    search = weekStart.plusWeeks((long) offset * rule.interval());
                    continue;
                }
                if (search.isBefore(thisWeekStart)) {
                    search = thisWeekStart;
                }
                if (days.contains(search.getDayOfWeek())) {
                    Instant nextStart = search.atTime(time).toInstant(ZoneOffset.UTC);
                    return new OccurrenceCursor(nextStart, weekStart, offset);
                }
                search = search.plusDays(1);
            }
            return null;
        }

        private static Instant firstWeeklyStart(Instant dtStart, LocalDate originWeekStart, RecurrenceRule rule) {
            LocalTime time = dtStart.atZone(ZoneOffset.UTC).toLocalTime();
            LocalDate originDate = dtStart.atZone(ZoneOffset.UTC).toLocalDate();
            Set<DayOfWeek> days = weeklyDays(dtStart, rule);
            LocalDate search = originDate;
            for (int week = 0; week < MAX_OCCURRENCES; week++) {
                LocalDate thisWeekStart = originWeekStart.plusWeeks((long) week * rule.interval());
                LocalDate thisWeekEnd = thisWeekStart.plusDays(6);
                if (search.isBefore(thisWeekStart)) {
                    search = thisWeekStart;
                }
                while (!search.isAfter(thisWeekEnd)) {
                    if (!search.isBefore(originDate) && days.contains(search.getDayOfWeek())) {
                        return search.atTime(time).toInstant(ZoneOffset.UTC);
                    }
                    search = search.plusDays(1);
                }
            }
            return null;
        }

        private static Set<DayOfWeek> weeklyDays(Instant dtStart, RecurrenceRule rule) {
            if (rule.byDays().isEmpty()) {
                return Set.of(dtStart.atZone(ZoneOffset.UTC).getDayOfWeek());
            }
            return rule.byDays();
        }
    }
}
