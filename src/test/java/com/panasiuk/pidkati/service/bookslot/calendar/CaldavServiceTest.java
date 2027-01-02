package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.CalendarOrigin;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaldavServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");

    @Mock
    private CalendarTokenService tokenService;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotReservationRepository reservationRepository;
    @Mock
    private BookslotCalendarConnectionRepository connectionRepository;
    @Mock
    private ExternalBusyService externalBusyService;
    @Mock
    private CalendarLiveHub liveHub;

    private Clock clock;
    private CaldavService service;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new CaldavService(
                tokenService,
                workspaceRepository,
                reservationRepository,
                connectionRepository,
                clock,
                externalBusyService,
                liveHub);
    }

    @Test
    void options_advertiseCalendarAccess() {
        CaldavResponse r = service.options();
        assertEquals(200, r.status());
        assertTrue(r.headers().get("DAV").contains("calendar-access"));
        assertTrue(r.headers().get("Allow").contains("PROPFIND"));
        assertTrue(r.headers().get("Allow").contains("REPORT"));
        assertTrue(r.headers().get("Allow").contains("PUT"));
        assertTrue(r.headers().get("Allow").contains("DELETE"));
    }

    @Test
    void handle_putForeignUid_is204() {
        stubAuth();
        String ics = busyIcs("phone-lunch");

        CaldavResponse r = service.handle(
                "PUT",
                "/caldav/ws1/calendar/phone-lunch.ics",
                basicAuth(),
                "0",
                ics);

        assertEquals(204, r.status());
        verify(externalBusyService).putFromCalDav("ws1", ics, clock);
        verify(liveHub).notifyWorkspace("ws1");
    }

    @Test
    void handle_putVisitUid_is403WriteDisabled() {
        stubAuth();
        doThrow(new VisitWriteForbiddenException())
                .when(externalBusyService).putFromCalDav(eq("ws1"), any(), eq(clock));

        CaldavResponse r = service.handle(
                "PUT",
                "/caldav/ws1/calendar/reservation-res_1@bookslot.ics",
                basicAuth(),
                "0",
                busyIcs("reservation-res_1@bookslot"));

        assertEquals(403, r.status());
        assertTrue(r.body().contains("write_disabled"));
        verify(liveHub, never()).notifyWorkspace(any());
    }

    @Test
    void handle_putTooManyVevents_is415() {
        stubAuth();
        doThrow(new IllegalArgumentException("too_many_vevents"))
                .when(externalBusyService).putFromCalDav(eq("ws1"), any(), eq(clock));

        CaldavResponse r = service.handle(
                "PUT", "/caldav/ws1/calendar/two.ics", basicAuth(), "0", "BEGIN:VCALENDAR");

        assertEquals(415, r.status());
    }

    @Test
    void handle_putIcsInvalid_is403WriteDisabled() {
        stubAuth();
        doThrow(new IllegalArgumentException("ics_invalid"))
                .when(externalBusyService).putFromCalDav(eq("ws1"), any(), eq(clock));

        CaldavResponse r = service.handle(
                "PUT", "/caldav/ws1/calendar/bad.ics", basicAuth(), "0", "not-ics");

        assertEquals(403, r.status());
        assertTrue(r.body().contains("write_disabled"));
    }

    @Test
    void handle_putDurationInvalid_is403WriteDisabled() {
        stubAuth();
        doThrow(new IllegalArgumentException("duration_invalid"))
                .when(externalBusyService).putFromCalDav(eq("ws1"), any(), eq(clock));

        CaldavResponse r = service.handle(
                "PUT", "/caldav/ws1/calendar/long.ics", basicAuth(), "0", busyIcs("long"));

        assertEquals(403, r.status());
        assertTrue(r.body().contains("write_disabled"));
    }

    @Test
    void handle_putRruleUnsupported_is403WriteDisabled() {
        stubAuth();
        doThrow(new IllegalArgumentException("rrule_unsupported"))
                .when(externalBusyService).putFromCalDav(eq("ws1"), any(), eq(clock));

        CaldavResponse r = service.handle(
                "PUT", "/caldav/ws1/calendar/yearly.ics", basicAuth(), "0", busyIcs("yearly"));

        assertEquals(403, r.status());
        assertTrue(r.body().contains("write_disabled"));
    }

    @Test
    void handle_deleteBusy_is204() {
        stubAuth();

        CaldavResponse r = service.handle(
                "DELETE",
                "/caldav/ws1/calendar/phone-lunch.ics",
                basicAuth(),
                "0",
                "");

        assertEquals(204, r.status());
        verify(externalBusyService).deleteFromCalDav("ws1", "phone-lunch");
        verify(liveHub).notifyWorkspace("ws1");
    }

    @Test
    void handle_deleteEncodedUid_decodesBeforeDelete() {
        stubAuth();

        CaldavResponse r = service.handle(
                "DELETE",
                "/caldav/ws1/calendar/phone%40lunch.ics",
                basicAuth(),
                "0",
                "");

        assertEquals(204, r.status());
        verify(externalBusyService).deleteFromCalDav("ws1", "phone@lunch");
    }

    @Test
    void handle_collectionDelete_is404AndDoesNotCallDeleteFromCalDav() {
        stubAuth();

        CaldavResponse r = service.handle(
                "DELETE",
                "/caldav/ws1/calendar/",
                basicAuth(),
                "0",
                "");

        assertEquals(404, r.status());
        verify(externalBusyService, never()).deleteFromCalDav(any(), any());
    }

    @Test
    void handle_deleteVisit_is403WriteDisabled() {
        stubAuth();
        doThrow(new VisitWriteForbiddenException())
                .when(externalBusyService).deleteFromCalDav("ws1", "reservation-res_1@bookslot");

        CaldavResponse r = service.handle(
                "DELETE",
                "/caldav/ws1/calendar/reservation-res_1%40bookslot.ics",
                basicAuth(),
                "0",
                "");

        assertEquals(403, r.status());
        assertTrue(r.body().contains("write_disabled"));
    }

    @Test
    void handle_mkcalendarAndProppatch_remain403WriteDisabled() {
        stubAuth();

        CaldavResponse mk = service.handle("MKCALENDAR", "/caldav/ws1/calendar/", basicAuth(), "0", "");
        CaldavResponse patch = service.handle("PROPPATCH", "/caldav/ws1/calendar/", basicAuth(), "0", "");

        assertEquals(403, mk.status());
        assertTrue(mk.body().contains("write_disabled"));
        assertEquals(403, patch.status());
        assertTrue(patch.body().contains("write_disabled"));
    }

    @Test
    void report_includesMappedEvent_omitsCancelled() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(confirmedVisit(), cancelledVisit()));

        String xml = service.report("ws1", "");

        assertTrue(xml.contains("reservation-res_1@bookslot"));
        assertFalse(xml.contains("reservation-res_x@bookslot"));
        assertTrue(xml.contains("DAV:"));
        assertTrue(xml.contains("urn:ietf:params:xml:ns:caldav"));

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(reservationRepository).findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                eq("ws1"), from.capture(), to.capture());
        assertEquals(NOW.minusSeconds(90L * 24 * 60 * 60), from.getValue());
        assertEquals(NOW.plusSeconds(400L * 24 * 60 * 60), to.getValue());
    }

    @Test
    void report_honorsTimeRangeClampedToDefaultWindow() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of());

        service.report("ws1", """
                <?xml version="1.0"?>
                <C:calendar-query xmlns:D="DAV:" xmlns:C="urn:ietf:params:xml:ns:caldav">
                  <C:filter>
                    <C:comp-filter name="VCALENDAR">
                      <C:comp-filter name="VEVENT">
                        <C:time-range start="20200101T000000Z" end="20300101T000000Z"/>
                      </C:comp-filter>
                    </C:comp-filter>
                  </C:filter>
                </C:calendar-query>
                """);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(reservationRepository).findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                eq("ws1"), from.capture(), to.capture());
        assertEquals(NOW.minusSeconds(90L * 24 * 60 * 60), from.getValue());
        assertEquals(NOW.plusSeconds(400L * 24 * 60 * 60), to.getValue());
    }

    @Test
    void report_narrowTimeRange_queriesRequestedWindow() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of());

        service.report("ws1", """
                <?xml version="1.0"?>
                <C:calendar-query xmlns:C="urn:ietf:params:xml:ns:caldav">
                  <C:filter>
                    <C:comp-filter name="VEVENT">
                      <C:time-range start="20261220T000000Z" end="20261227T000000Z"/>
                    </C:comp-filter>
                  </C:filter>
                </C:calendar-query>
                """);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(reservationRepository).findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                eq("ws1"), from.capture(), to.capture());
        assertEquals(Instant.parse("2026-12-20T00:00:00Z"), from.getValue());
        assertEquals(Instant.parse("2026-12-27T00:00:00Z"), to.getValue());
    }

    @Test
    void report_calendarMultiget_filtersByHrefUid() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(confirmedVisit(), otherConfirmedVisit()));

        String xml = service.report("ws1", """
                <?xml version="1.0"?>
                <C:calendar-multiget xmlns:D="DAV:" xmlns:C="urn:ietf:params:xml:ns:caldav">
                  <D:prop><D:getetag/><C:calendar-data/></D:prop>
                  <D:href>/caldav/ws1/calendar/reservation-res_1@bookslot.ics</D:href>
                </C:calendar-multiget>
                """);

        assertTrue(xml.contains("reservation-res_1@bookslot"));
        assertFalse(xml.contains("reservation-res_2@bookslot"));
    }

    @Test
    void report_calendarMultiget_matchesPercentEncodedUidHref() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(confirmedVisit(), otherConfirmedVisit()));

        String xml = service.report("ws1", """
                <?xml version="1.0"?>
                <C:calendar-multiget xmlns:D="DAV:" xmlns:C="urn:ietf:params:xml:ns:caldav">
                  <D:prop><D:getetag/><C:calendar-data/></D:prop>
                  <D:href>/caldav/ws1/calendar/reservation-res_1%40bookslot.ics</D:href>
                </C:calendar-multiget>
                """);

        assertTrue(xml.contains("reservation-res_1@bookslot"));
        assertFalse(xml.contains("reservation-res_2@bookslot"));
    }

    @Test
    void report_withoutTimeRangeOrHref_dumpsDefaultWindow() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(confirmedVisit(), otherConfirmedVisit()));

        String xml = service.report("ws1", """
                <?xml version="1.0"?>
                <C:calendar-query xmlns:C="urn:ietf:params:xml:ns:caldav">
                  <C:filter><C:comp-filter name="VEVENT"/></C:filter>
                </C:calendar-query>
                """);

        assertTrue(xml.contains("reservation-res_1@bookslot"));
        assertTrue(xml.contains("reservation-res_2@bookslot"));
        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(reservationRepository).findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                eq("ws1"), from.capture(), to.capture());
        assertEquals(NOW.minusSeconds(90L * 24 * 60 * 60), from.getValue());
        assertEquals(NOW.plusSeconds(400L * 24 * 60 * 60), to.getValue());
    }

    @Test
    void get_collection_returnsTextCalendar() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(confirmedVisit(), otherConfirmedVisit()));

        CaldavResponse r = service.get("ws1", "/caldav/ws1/calendar/");

        assertEquals(200, r.status());
        assertTrue(r.headers().get("Content-Type").startsWith("text/calendar"));
        assertTrue(r.body().contains("BEGIN:VCALENDAR"));
        assertTrue(r.body().contains("reservation-res_1@bookslot"));
        assertTrue(r.body().contains("reservation-res_2@bookslot"));
    }

    @Test
    void get_uidIcs_returnsSingleEvent() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(confirmedVisit(), otherConfirmedVisit()));

        CaldavResponse encoded = service.get("ws1", "/caldav/ws1/calendar/reservation-res_1%40bookslot.ics");
        assertEquals(200, encoded.status());
        assertTrue(encoded.body().contains("UID:reservation-res_1@bookslot"));

        CaldavResponse r = service.get("ws1", "/caldav/ws1/calendar/reservation-res_1@bookslot.ics");

        assertEquals(200, r.status());
        assertTrue(r.headers().get("Content-Type").startsWith("text/calendar"));
        assertTrue(r.body().contains("UID:reservation-res_1@bookslot"));
        assertFalse(r.body().contains("UID:reservation-res_2@bookslot"));
    }

    @Test
    void get_externalBusy_usesClientUidInHrefAndIcs() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(externalBusy()));

        CaldavResponse r = service.get("ws1", "/caldav/ws1/calendar/phone-lunch.ics");

        assertEquals(200, r.status());
        assertTrue(r.body().contains("UID:phone-lunch"));
        assertFalse(r.body().contains("UID:reservation-rsv_ext@bookslot"));

        String xml = service.propfind("ws1", "/caldav/ws1/calendar/", "1");
        assertTrue(xml.contains("/caldav/ws1/calendar/phone-lunch.ics"));
        assertFalse(xml.contains("reservation-rsv_ext"));
    }

    @Test
    void get_unknownUid_is404() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(confirmedVisit()));

        CaldavResponse r = service.get("ws1", "/caldav/ws1/calendar/reservation-missing@bookslot.ics");

        assertEquals(404, r.status());
    }

    @Test
    void head_returnsEmptyBody() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(tokenService.matches("ws1", "token")).thenReturn(true);
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(confirmedVisit()));

        CaldavResponse r = service.handle(
                "HEAD",
                "/caldav/ws1/calendar/",
                "Basic " + java.util.Base64.getEncoder()
                        .encodeToString("salon:token".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                "0",
                "");

        assertEquals(200, r.status());
        assertEquals("", r.body());
        assertTrue(r.headers().get("Content-Type").startsWith("text/calendar"));
    }

    @Test
    void unauthorized_whenPasswordWrong() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(tokenService.matches("ws1", "wrong")).thenReturn(false);

        CaldavResponse r = service.authorize("ws1", "salon", "wrong");

        assertEquals(401, r.status());
        assertTrue(r.headers().get("WWW-Authenticate").contains("Basic realm=\"Bookslot CalDAV\""));
    }

    @Test
    void wellKnown_redirects() {
        CaldavResponse r = service.wellKnown();
        assertEquals(301, r.status());
        assertEquals("/caldav/", r.headers().get("Location"));
    }

    @Test
    void unauthorized_whenUsernameNotHostLabel() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        CaldavResponse r = service.authorize("ws1", "other", "token");
        assertEquals(401, r.status());
    }

    @Test
    void propfind_principalDepth1_listsCalendarCollection() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of());

        String xml = service.propfind("ws1", "/caldav/ws1/", "1");

        assertTrue(xml.contains("<D:href>/caldav/ws1/</D:href>"));
        assertTrue(xml.contains("<D:href>/caldav/ws1/calendar/</D:href>"));
        assertTrue(xml.contains("<C:calendar/>"));
        assertTrue(xml.contains("calendar-query"));
        assertFalse(xml.contains("reservation-res_1@bookslot"));
    }

    @Test
    void propfind_calendar_includesWriteContentAndUnbindPrivileges() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of());

        String xml = service.propfind("ws1", "/caldav/ws1/calendar/", "0");

        assertTrue(xml.contains("current-user-privilege-set"));
        assertTrue(xml.contains("write-content"));
        assertTrue(xml.contains("unbind"));
    }

    @Test
    void handle_rootCaldav_resolvesWorkspaceFromUsername() {
        when(workspaceRepository.findByHostLabel("salon")).thenReturn(Optional.of(workspace()));
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(tokenService.matches("ws1", "token")).thenReturn(true);
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of());

        CaldavResponse r = service.handle(
                "PROPFIND",
                "/caldav/",
                "Basic " + java.util.Base64.getEncoder()
                        .encodeToString("salon:token".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                "1",
                "");

        assertEquals(207, r.status());
        assertTrue(r.body().contains("/caldav/ws1/calendar/"));
    }

    @Test
    void propfind_getctagUsesTokenVersionAndLatestUpdatedAt() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(connectionRepository.findById("ws1")).thenReturn(Optional.of(
                new BookslotCalendarConnection().setWorkspaceId("ws1").setCaldavTokenVersion(3)));
        BookslotReservation visit = confirmedVisit();
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(visit));
        String xml = service.propfind("ws1", "/caldav/ws1/calendar/", "0");
        long millis = visit.getUpdatedAt().toInstant(ZoneOffset.UTC).toEpochMilli();
        assertTrue(xml.contains("3-" + millis));
        assertTrue(xml.contains("http://calendarserver.org/ns/"));
    }

    private void stubAuth() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(tokenService.matches("ws1", "token")).thenReturn(true);
    }

    private static String basicAuth() {
        return "Basic " + Base64.getEncoder()
                .encodeToString("salon:token".getBytes(StandardCharsets.UTF_8));
    }

    private static String busyIcs(String uid) {
        return "BEGIN:VCALENDAR\r\n"
                + "BEGIN:VEVENT\r\n"
                + "UID:" + uid + "\r\n"
                + "DTSTART:20261226T120000Z\r\n"
                + "DTEND:20261226T130000Z\r\n"
                + "SUMMARY:Lunch\r\n"
                + "END:VEVENT\r\n"
                + "END:VCALENDAR";
    }

    private static BookslotWorkspace workspace() {
        return new BookslotWorkspace()
                .setId("ws1")
                .setHostLabel("salon")
                .setIanaTimeZone("UTC")
                .setTitlesByLocale(Map.of("en", "Salon"));
    }

    private static BookslotReservation confirmedVisit() {
        return new BookslotReservation()
                .setId("res_1")
                .setWorkspaceId("ws1")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Koval")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(45)
                        .setTitlesByLocale(Map.of("en", "Cut")))
                .setUpdatedAt(LocalDateTime.of(2026, 12, 26, 10, 0));
    }

    private static BookslotReservation cancelledVisit() {
        return new BookslotReservation()
                .setId("res_x")
                .setWorkspaceId("ws1")
                .setStatus(BookslotReservationStatus.CANCELLED)
                .setStartsAt(Instant.parse("2026-12-26T11:00:00Z"));
    }

    private static BookslotReservation externalBusy() {
        return new BookslotReservation()
                .setId("rsv_ext")
                .setWorkspaceId("ws1")
                .setStatus(BookslotReservationStatus.BLOCKED)
                .setCalendarOrigin(CalendarOrigin.EXTERNAL)
                .setExternalEventUid("phone-lunch")
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Lunch")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot().setDurationMinutes(60));
    }

    private static BookslotReservation otherConfirmedVisit() {
        return new BookslotReservation()
                .setId("res_2")
                .setWorkspaceId("ws1")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(Instant.parse("2026-12-26T14:00:00Z"))
                .setGuestGivenName("Ivan")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(30)
                        .setTitlesByLocale(Map.of("en", "Color")));
    }
}
