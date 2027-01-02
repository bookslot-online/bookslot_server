package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.CalendarOrigin;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import org.apache.commons.lang3.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

public final class CalendarEventMapper {

    private static final int DEFAULT_DURATION_MINUTES = 30;
    private static final String UID_PREFIX = "reservation-";
    private static final String UID_SUFFIX = "@bookslot";
    private static final String FALLBACK_TIME_ZONE = "UTC";
    private static final String BLANK_PHONE = "—";
    private static final String ICS_TENTATIVE = "TENTATIVE";
    private static final String ICS_CONFIRMED = "CONFIRMED";
    private static final String TITLE_UK = "uk";
    private static final String TITLE_EN = "en";

    private CalendarEventMapper() {
    }

    public static CalendarEvent toEvent(BookslotReservation reservation, String ianaTimeZone) {
        if (reservation.getStatus() == BookslotReservationStatus.CANCELLED) {
            return null;
        }

        String serviceTitle = serviceTitle(reservation.getTreatmentSnapshot());
        String clientName = clientName(reservation);
        String phone = StringUtils.isBlank(reservation.getGuestPhone())
                ? BLANK_PHONE
                : reservation.getGuestPhone().trim();

        Instant dtStart = reservation.getStartsAt();
        Instant dtEnd = dtStart.plus(Duration.ofMinutes(durationMinutes(reservation.getTreatmentSnapshot())));

        return new CalendarEvent(
                uid(reservation),
                dtStart,
                dtEnd,
                summary(reservation, serviceTitle, clientName),
                description(serviceTitle, clientName, phone, reservation.getStatus()),
                icsStatus(reservation.getStatus()),
                timeZone(ianaTimeZone),
                kind(reservation.getStatus()),
                false
        );
    }

    static String uid(BookslotReservation reservation) {
        if (reservation.getCalendarOrigin() == CalendarOrigin.EXTERNAL
                && StringUtils.isNotBlank(reservation.getExternalEventUid())) {
            return reservation.getExternalEventUid();
        }
        return UID_PREFIX + reservation.getId() + UID_SUFFIX;
    }

    static String summary(BookslotReservation reservation, String serviceTitle, String clientName) {
        if (reservation.getStatus() == BookslotReservationStatus.BLOCKED) {
            return StringUtils.defaultString(reservation.getGuestGivenName());
        }
        return (serviceTitle + " — " + clientName).trim();
    }

    static String description(
            String serviceTitle,
            String clientName,
            String phone,
            BookslotReservationStatus status
    ) {
        return "Service: " + serviceTitle
                + "\nClient: " + clientName
                + "\nPhone: " + phone
                + "\nStatus: " + status.name();
    }

    static String icsStatus(BookslotReservationStatus status) {
        if (status == BookslotReservationStatus.PENDING) {
            return ICS_TENTATIVE;
        }
        return ICS_CONFIRMED;
    }

    static CalendarEventKind kind(BookslotReservationStatus status) {
        if (status == BookslotReservationStatus.BLOCKED) {
            return CalendarEventKind.BUSY;
        }
        return CalendarEventKind.VISIT;
    }

    static String timeZone(String ianaTimeZone) {
        if (StringUtils.isBlank(ianaTimeZone)) {
            return FALLBACK_TIME_ZONE;
        }
        return ianaTimeZone.trim();
    }

    static int durationMinutes(ReservationTreatmentSnapshot snapshot) {
        if (snapshot == null || snapshot.getDurationMinutes() <= 0) {
            return DEFAULT_DURATION_MINUTES;
        }
        return snapshot.getDurationMinutes();
    }

    static String serviceTitle(ReservationTreatmentSnapshot snapshot) {
        if (snapshot == null || snapshot.getTitlesByLocale() == null) {
            return "";
        }
        Map<String, String> titles = snapshot.getTitlesByLocale();
        String uk = titles.get(TITLE_UK);
        if (StringUtils.isNotBlank(uk)) {
            return uk.trim();
        }
        String en = titles.get(TITLE_EN);
        if (StringUtils.isNotBlank(en)) {
            return en.trim();
        }
        for (String value : titles.values()) {
            if (StringUtils.isNotBlank(value)) {
                return value.trim();
            }
        }
        return "";
    }

    static String clientName(BookslotReservation reservation) {
        String given = StringUtils.defaultString(reservation.getGuestGivenName()).trim();
        String family = StringUtils.defaultString(reservation.getGuestFamilyName()).trim();
        return (given + " " + family).trim();
    }
}
