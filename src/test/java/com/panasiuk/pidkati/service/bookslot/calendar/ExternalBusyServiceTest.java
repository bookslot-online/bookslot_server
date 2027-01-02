package com.panasiuk.pidkati.service.bookslot.calendar;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.CalendarOrigin;
import com.panasiuk.pidkati.model.bookslot.ExternalCalendarSource;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotSlotOccupancyRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.SlotOccupancyWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExternalBusyServiceTest {

    private static final String WORKSPACE_ID = "ws_1";
    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Instant LUNCH_START = Instant.parse("2026-12-26T10:00:00Z");

    @Mock
    private BookslotReservationRepository reservationRepository;
    @Mock
    private SlotOccupancyWriter occupancyWriter;
    @Mock
    private BookslotSlotOccupancyRepository occupancyRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private GoogleCalendarPublisher publisher;

    private ExternalBusyService service;

    @BeforeEach
    void setUp() {
        service = new ExternalBusyService(
                reservationRepository, occupancyWriter, occupancyRepository, workspaceRepository, publisher);
    }

    @Test
    void putLunchCreatesBlockedExternalCalDavRow() {
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.CALDAV, "phone-lunch"))
                .thenReturn(List.of());
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.putFromCalDav(WORKSPACE_ID, vevent(
                "UID:phone-lunch\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\nSUMMARY:Lunch\r\n"),
                CLOCK);

        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(saved.capture());
        BookslotReservation row = saved.getValue();
        assertTrue(row.getId().startsWith("rsv_"));
        assertEquals(12, row.getId().substring(4).length());
        assertEquals(WORKSPACE_ID, row.getWorkspaceId());
        assertEquals(BookslotReservationStatus.BLOCKED, row.getStatus());
        assertEquals(CalendarOrigin.EXTERNAL, row.getCalendarOrigin());
        assertEquals(ExternalCalendarSource.CALDAV, row.getExternalSource());
        assertEquals("phone-lunch", row.getExternalEventUid());
        assertNull(row.getRecurrenceMasterUid());
        assertEquals("Lunch", row.getGuestGivenName());
        assertEquals(LUNCH_START, row.getStartsAt());
        assertEquals(60, row.getTreatmentSnapshot().getDurationMinutes());
        verify(occupancyWriter).occupyFreeTicks(WORKSPACE_ID, row.getId(), LUNCH_START, 60);
        verify(occupancyWriter, never()).occupyExclusive(anyString(), anyString(), any(), anyInt(), anyInt());
    }

    @Test
    void putVisitKindThrowsVisitWriteForbidden() {
        assertThrows(VisitWriteForbiddenException.class, () -> service.putFromCalDav(
                WORKSPACE_ID,
                vevent("UID:phone-visit\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\n"
                        + "SUMMARY:Cut\r\nX-BOOKSLOT-KIND:VISIT\r\n"),
                CLOCK));
        verify(reservationRepository, never()).save(any());
        verifyNoInteractions(occupancyWriter);
    }

    @Test
    void putBookslotVisitUidThrowsVisitWriteForbidden() {
        when(reservationRepository.findById("res_1")).thenReturn(Optional.of(confirmedVisit("res_1")));

        assertThrows(VisitWriteForbiddenException.class, () -> service.putFromCalDav(
                WORKSPACE_ID,
                vevent("UID:reservation-res_1@bookslot\r\nDTSTART:20261226T100000Z\r\n"
                        + "DTEND:20261226T110000Z\r\nSUMMARY:Cut\r\n"),
                CLOCK));
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void putOverlappingConfirmedVisitDoesNotThrowAndLeavesVisitUnchanged() {
        BookslotReservation visit = confirmedVisit("res_visit");
        Instant originalStart = visit.getStartsAt();
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.CALDAV, "phone-lunch"))
                .thenReturn(List.of());
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.putFromCalDav(WORKSPACE_ID, vevent(
                "UID:phone-lunch\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\nSUMMARY:Lunch\r\n"),
                CLOCK);

        assertEquals(originalStart, visit.getStartsAt());
        assertEquals(BookslotReservationStatus.CONFIRMED, visit.getStatus());
        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(saved.capture());
        assertEquals(BookslotReservationStatus.BLOCKED, saved.getValue().getStatus());
        assertEquals("res_visit", visit.getId());
        verify(occupancyWriter).occupyFreeTicks(eq(WORKSPACE_ID), anyString(), eq(LUNCH_START), eq(60));
        verify(occupancyWriter, never()).occupyExclusive(anyString(), anyString(), any(), anyInt(), anyInt());
    }

    @Test
    void deleteBlankUidDoesNotQueryOrDeleteRows() {
        service.deleteFromCalDav(WORKSPACE_ID, null);
        service.deleteFromCalDav(WORKSPACE_ID, "  ");

        verify(reservationRepository, never()).findByWorkspaceIdAndRecurrenceMasterUid(any(), any());
        verify(reservationRepository, never()).findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                any(), any(), any());
        verify(occupancyRepository, never()).deleteByReservationId(anyString());
        verify(reservationRepository, never()).deleteById(anyString());
    }

    @Test
    void putAllDayUsesWorkspaceZoneNotUtcMidnight() {
        when(workspaceRepository.findById(WORKSPACE_ID)).thenReturn(Optional.of(
                new BookslotWorkspace().setId(WORKSPACE_ID).setIanaTimeZone("Europe/Kyiv")));
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.CALDAV, "holiday"))
                .thenReturn(List.of());
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.putFromCalDav(WORKSPACE_ID, vevent(
                "UID:holiday\r\nDTSTART;VALUE=DATE:20261226\r\nDTEND;VALUE=DATE:20261227\r\n"
                        + "SUMMARY:Holiday\r\n"),
                CLOCK);

        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(saved.capture());
        Instant kyivStart = Instant.parse("2026-12-25T22:00:00Z");
        assertEquals(kyivStart, saved.getValue().getStartsAt());
        assertEquals(24 * 60, saved.getValue().getTreatmentSnapshot().getDurationMinutes());
        verify(occupancyWriter).occupyFreeTicks(WORKSPACE_ID, saved.getValue().getId(), kyivStart, 24 * 60);
    }

    @Test
    void deleteBusyRemovesRowAndOccupancy() {
        BookslotReservation busy = externalBusy("rsv_busy", "phone-lunch", LUNCH_START);
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.CALDAV, "phone-lunch"))
                .thenReturn(List.of(busy));
        when(reservationRepository.findByWorkspaceIdAndRecurrenceMasterUid(WORKSPACE_ID, "phone-lunch"))
                .thenReturn(List.of());

        service.deleteFromCalDav(WORKSPACE_ID, "phone-lunch");

        verify(occupancyRepository).deleteByReservationId("rsv_busy");
        verify(reservationRepository).deleteById("rsv_busy");
    }

    @Test
    void deleteVisitUidThrowsVisitWriteForbidden() {
        when(reservationRepository.findById("res_1")).thenReturn(Optional.of(confirmedVisit("res_1")));

        assertThrows(VisitWriteForbiddenException.class,
                () -> service.deleteFromCalDav(WORKSPACE_ID, "reservation-res_1@bookslot"));
        verify(occupancyRepository, never()).deleteByReservationId(anyString());
        verify(reservationRepository, never()).deleteById(anyString());
    }

    @Test
    void putRejectsInvalidDurationAndUnsupportedRrule() {
        IllegalArgumentException tooShort = assertThrows(IllegalArgumentException.class, () ->
                service.putFromCalDav(WORKSPACE_ID, vevent(
                        "UID:short\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T100000Z\r\nSUMMARY:X\r\n"),
                        CLOCK));
        assertEquals("duration_invalid", tooShort.getMessage());

        IllegalArgumentException tooLong = assertThrows(IllegalArgumentException.class, () ->
                service.putFromCalDav(WORKSPACE_ID, vevent(
                        "UID:long\r\nDTSTART:20261226T100000Z\r\nDTEND:20270103T100000Z\r\nSUMMARY:X\r\n"),
                        CLOCK));
        assertEquals("duration_invalid", tooLong.getMessage());

        IllegalArgumentException rrule = assertThrows(IllegalArgumentException.class, () ->
                service.putFromCalDav(WORKSPACE_ID, vevent(
                        "UID:monthly\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\n"
                                + "SUMMARY:X\r\nRRULE:FREQ=MONTHLY;COUNT=2\r\n"),
                        CLOCK));
        assertEquals("rrule_unsupported", rrule.getMessage());
    }

    @Test
    void putRejectsInvalidIcsAndTooManyVevents() {
        IllegalArgumentException empty = assertThrows(IllegalArgumentException.class, () ->
                service.putFromCalDav(WORKSPACE_ID, "BEGIN:VCALENDAR\r\nEND:VCALENDAR", CLOCK));
        assertEquals("ics_invalid", empty.getMessage());

        String twoEvents = vevent("UID:a\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\nSUMMARY:A\r\n")
                + "\r\nBEGIN:VEVENT\r\nUID:b\r\nDTSTART:20261226T120000Z\r\nDTEND:20261226T130000Z\r\n"
                + "SUMMARY:B\r\nEND:VEVENT";
        IllegalArgumentException many = assertThrows(IllegalArgumentException.class, () ->
                service.putFromCalDav(WORKSPACE_ID, twoEvents, CLOCK));
        assertEquals("too_many_vevents", many.getMessage());
    }

    @Test
    void putMovedBusyDeletesOldOccupancyBeforeOccupyingNewTicks() {
        BookslotReservation existing = externalBusy("rsv_busy", "phone-lunch", LUNCH_START);
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.CALDAV, "phone-lunch"))
                .thenReturn(List.of(existing));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Instant movedStart = Instant.parse("2026-12-26T10:30:00Z");
        service.putFromCalDav(WORKSPACE_ID, vevent(
                "UID:phone-lunch\r\nDTSTART:20261226T103000Z\r\nDTEND:20261226T113000Z\r\nSUMMARY:Lunch\r\n"),
                CLOCK);

        InOrder order = inOrder(occupancyRepository, occupancyWriter);
        order.verify(occupancyRepository).deleteByReservationId("rsv_busy");
        order.verify(occupancyWriter).occupyFreeTicks(eq(WORKSPACE_ID), anyString(), eq(movedStart), eq(60));
        verify(reservationRepository).deleteById("rsv_busy");
    }

    @Test
    void applyGoogleCancelledBusyDeletesRowAndOccupancy() {
        BookslotReservation busy = googleBusy("rsv_g", "evt_busy", LUNCH_START);
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.GOOGLE, "evt_busy"))
                .thenReturn(List.of(busy));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"evt_busy\",\"status\":\"cancelled\",\"summary\":\"Lunch\","
                        + "\"start\":{\"dateTime\":\"2026-12-26T10:00:00Z\"},"
                        + "\"end\":{\"dateTime\":\"2026-12-26T11:00:00Z\"}}"),
                CLOCK);

        verify(occupancyRepository).deleteByReservationId("rsv_g");
        verify(reservationRepository).deleteById("rsv_g");
        verify(reservationRepository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void applyGoogleVisitTimeChangeDoesNotUpdateMongoAndRepushes() {
        BookslotReservation visit = confirmedVisit("res_1");
        Instant originalStart = visit.getStartsAt();
        when(reservationRepository.findById("res_1")).thenReturn(Optional.of(visit));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"evt_visit\",\"status\":\"confirmed\",\"summary\":\"Cut\","
                        + "\"start\":{\"dateTime\":\"2026-12-26T11:00:00Z\"},"
                        + "\"end\":{\"dateTime\":\"2026-12-26T12:00:00Z\"},"
                        + "\"extendedProperties\":{\"private\":{"
                        + "\"bookslotKind\":\"VISIT\",\"bookslotReservationId\":\"res_1\"}}}"),
                CLOCK);

        assertEquals(originalStart, visit.getStartsAt());
        verify(publisher).sync(visit, false);
        verify(reservationRepository, never()).save(any());
        verify(occupancyWriter, never()).occupyFreeTicks(anyString(), anyString(), any(), anyInt());
    }

    @Test
    void applyGoogleMatchingVisitDoesNotRepush() {
        BookslotReservation visit = confirmedVisit("res_1")
                .setGuestGivenName("Sam");
        visit.getTreatmentSnapshot().setTitlesByLocale(Map.of("en", "Cut"));
        when(reservationRepository.findById("res_1")).thenReturn(Optional.of(visit));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"evt_visit\",\"status\":\"confirmed\",\"summary\":\"Cut — Sam\","
                        + "\"start\":{\"dateTime\":\"2026-12-26T10:00:00Z\"},"
                        + "\"end\":{\"dateTime\":\"2026-12-26T11:00:00Z\"},"
                        + "\"extendedProperties\":{\"private\":{"
                        + "\"bookslotKind\":\"VISIT\",\"bookslotReservationId\":\"res_1\"}}}"),
                CLOCK);

        verify(publisher, never()).sync(any(), eq(false));
        verify(reservationRepository, never()).save(any());
        verify(occupancyWriter, never()).occupyFreeTicks(anyString(), anyString(), any(), anyInt());
        assertEquals(LUNCH_START, visit.getStartsAt());
    }

    @Test
    void applyGoogleForeignBusyUpsertsGoogleBlockedRow() {
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.GOOGLE, "evt_lunch"))
                .thenReturn(List.of());
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"evt_lunch\",\"status\":\"confirmed\",\"summary\":\"Lunch\","
                        + "\"start\":{\"dateTime\":\"2026-12-26T10:00:00Z\"},"
                        + "\"end\":{\"dateTime\":\"2026-12-26T11:00:00Z\"}}"),
                CLOCK);

        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(saved.capture());
        BookslotReservation row = saved.getValue();
        assertEquals(BookslotReservationStatus.BLOCKED, row.getStatus());
        assertEquals(CalendarOrigin.EXTERNAL, row.getCalendarOrigin());
        assertEquals(ExternalCalendarSource.GOOGLE, row.getExternalSource());
        assertEquals("evt_lunch", row.getExternalEventUid());
        assertNull(row.getRecurrenceMasterUid());
        assertEquals(LUNCH_START, row.getStartsAt());
        assertEquals(60, row.getTreatmentSnapshot().getDurationMinutes());
        verify(occupancyWriter).occupyFreeTicks(WORKSPACE_ID, row.getId(), LUNCH_START, 60);
        verify(occupancyWriter, never()).occupyExclusive(anyString(), anyString(), any(), anyInt(), anyInt());
        verifyNoInteractions(publisher);
    }

    @Test
    void applyGoogleRecurringInstanceUsesEventIdAndMasterUid() {
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.GOOGLE, "evt_inst"))
                .thenReturn(List.of());
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"evt_inst\",\"recurringEventId\":\"evt_master\",\"status\":\"confirmed\","
                        + "\"summary\":\"Lunch\","
                        + "\"start\":{\"dateTime\":\"2026-12-26T10:00:00Z\"},"
                        + "\"end\":{\"dateTime\":\"2026-12-26T11:00:00Z\"}}"),
                CLOCK);

        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(saved.capture());
        assertEquals("evt_inst", saved.getValue().getExternalEventUid());
        assertEquals("evt_master", saved.getValue().getRecurrenceMasterUid());
        assertEquals(ExternalCalendarSource.GOOGLE, saved.getValue().getExternalSource());
    }

    @Test
    void applyGoogleBusyWithBookslotReservationIdUpdatesExistingBlockedAndDoesNotInsertSecond() {
        BookslotReservation busy = googleBusy("rsv_busy", "reservation-rsv_busy@bookslot", LUNCH_START);
        busy.setGoogleCalendarEventId("gcal_old");
        when(reservationRepository.findById("rsv_busy")).thenReturn(Optional.of(busy));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Instant movedStart = Instant.parse("2026-12-26T10:30:00Z");
        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"gcal_new\",\"status\":\"confirmed\",\"summary\":\"Lunch\","
                        + "\"start\":{\"dateTime\":\"2026-12-26T10:30:00Z\"},"
                        + "\"end\":{\"dateTime\":\"2026-12-26T11:30:00Z\"},"
                        + "\"extendedProperties\":{\"private\":{"
                        + "\"bookslotKind\":\"BUSY\",\"bookslotReservationId\":\"rsv_busy\"}}}"),
                CLOCK);

        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(saved.capture());
        assertEquals("rsv_busy", saved.getValue().getId());
        assertEquals(movedStart, saved.getValue().getStartsAt());
        assertEquals("gcal_old", saved.getValue().getGoogleCalendarEventId());
        assertEquals("reservation-rsv_busy@bookslot", saved.getValue().getExternalEventUid());
        verify(occupancyWriter).occupyFreeTicks(WORKSPACE_ID, "rsv_busy", movedStart, 60);
        verify(reservationRepository, never()).deleteById(anyString());
        verify(reservationRepository, never()).findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                anyString(), any(), anyString());
        verifyNoInteractions(publisher);
    }

    @Test
    void applyGoogleMatchedBlockedSetsGoogleCalendarEventIdWhenBlank() {
        BookslotReservation busy = googleBusy("rsv_busy", "reservation-rsv_busy@bookslot", LUNCH_START);
        busy.setGoogleCalendarEventId(null);
        when(reservationRepository.findById("rsv_busy")).thenReturn(Optional.of(busy));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"gcal_new\",\"status\":\"confirmed\",\"summary\":\"Lunch\","
                        + "\"start\":{\"dateTime\":\"2026-12-26T10:00:00Z\"},"
                        + "\"end\":{\"dateTime\":\"2026-12-26T11:00:00Z\"},"
                        + "\"extendedProperties\":{\"private\":{"
                        + "\"bookslotKind\":\"BUSY\",\"bookslotReservationId\":\"rsv_busy\"}}}"),
                CLOCK);

        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(saved.capture());
        assertEquals("rsv_busy", saved.getValue().getId());
        assertEquals("gcal_new", saved.getValue().getGoogleCalendarEventId());
        verifyNoInteractions(publisher);
    }

    @Test
    void applyGoogleCancelledBusyWithBookslotReservationIdDeletesOriginal() {
        BookslotReservation busy = googleBusy("rsv_busy", "reservation-rsv_busy@bookslot", LUNCH_START);
        when(reservationRepository.findById("rsv_busy")).thenReturn(Optional.of(busy));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"gcal_new\",\"status\":\"cancelled\",\"summary\":\"Lunch\","
                        + "\"extendedProperties\":{\"private\":{"
                        + "\"bookslotKind\":\"BUSY\",\"bookslotReservationId\":\"rsv_busy\"}}}"),
                CLOCK);

        verify(occupancyRepository).deleteByReservationId("rsv_busy");
        verify(reservationRepository).deleteById("rsv_busy");
        verify(reservationRepository, never()).save(any());
        verify(reservationRepository, never()).findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                anyString(), eq(ExternalCalendarSource.GOOGLE), eq("gcal_new"));
        verifyNoInteractions(publisher);
    }

    @Test
    void applyGoogleCancelledMasterDeletesRowsByRecurrenceMasterUid() {
        BookslotReservation instance = googleBusy("rsv_inst", "evt_inst", LUNCH_START);
        instance.setRecurrenceMasterUid("evt_master");
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.GOOGLE, "evt_master"))
                .thenReturn(List.of());
        when(reservationRepository.findByWorkspaceIdAndRecurrenceMasterUid(WORKSPACE_ID, "evt_master"))
                .thenReturn(List.of(instance));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"evt_master\",\"status\":\"cancelled\",\"recurrence\":[\"RRULE:FREQ=DAILY\"]}"),
                CLOCK);

        verify(occupancyRepository).deleteByReservationId("rsv_inst");
        verify(reservationRepository).deleteById("rsv_inst");
    }

    @Test
    void applyGoogleAllDayDatesUseWorkspaceIanaTimeZone() {
        when(workspaceRepository.findById(WORKSPACE_ID)).thenReturn(Optional.of(
                new BookslotWorkspace().setId(WORKSPACE_ID).setIanaTimeZone("America/New_York")));
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.GOOGLE, "evt_allday"))
                .thenReturn(List.of());
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"evt_allday\",\"status\":\"confirmed\",\"summary\":\"Holiday\","
                        + "\"start\":{\"date\":\"2026-12-26\"},"
                        + "\"end\":{\"date\":\"2026-12-27\"}}"),
                CLOCK);

        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(saved.capture());
        Instant localMidnight = Instant.parse("2026-12-26T05:00:00Z");
        assertEquals(localMidnight, saved.getValue().getStartsAt());
        assertEquals(1440, saved.getValue().getTreatmentSnapshot().getDurationMinutes());
        verify(occupancyWriter).occupyFreeTicks(WORKSPACE_ID, saved.getValue().getId(), localMidnight, 1440);
    }

    @Test
    void applyGoogleDateTimeWithoutOffsetUsesEventTimeZone() {
        when(workspaceRepository.findById(WORKSPACE_ID)).thenReturn(Optional.of(
                new BookslotWorkspace().setId(WORKSPACE_ID).setIanaTimeZone("UTC")));
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.GOOGLE, "evt_local"))
                .thenReturn(List.of());
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.applyGoogleEvent(WORKSPACE_ID, googleEvent(
                "{\"id\":\"evt_local\",\"status\":\"confirmed\",\"summary\":\"Lunch\","
                        + "\"start\":{\"dateTime\":\"2026-12-26T10:00:00\",\"timeZone\":\"America/New_York\"},"
                        + "\"end\":{\"dateTime\":\"2026-12-26T11:00:00\",\"timeZone\":\"America/New_York\"}}"),
                CLOCK);

        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(saved.capture());
        Instant easternTen = Instant.parse("2026-12-26T15:00:00Z");
        assertEquals(easternTen, saved.getValue().getStartsAt());
        assertEquals(60, saved.getValue().getTreatmentSnapshot().getDurationMinutes());
        verify(occupancyWriter).occupyFreeTicks(WORKSPACE_ID, saved.getValue().getId(), easternTen, 60);
    }

    @Test
    void deleteStaleExternalGoogleBusyRemovesMissingUidsAndKeepsBookslotOrigin() {
        BookslotReservation stale = googleBusy("rsv_stale", "evt_gone", LUNCH_START);
        BookslotReservation kept = googleBusy("rsv_kept", "evt_live", LUNCH_START);
        BookslotReservation bookslotBusy = googleBusy("rsv_ours", "evt_ours", LUNCH_START)
                .setCalendarOrigin(CalendarOrigin.BOOKSLOT)
                .setExternalSource(ExternalCalendarSource.NONE);
        Instant from = NOW.minus(ExternalBusyService.WINDOW_PAST);
        Instant to = NOW.plus(ExternalBusyService.WINDOW_FUTURE);
        when(reservationRepository.findByWorkspaceIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
                WORKSPACE_ID, from, to))
                .thenReturn(List.of(stale, kept, bookslotBusy));

        service.deleteStaleExternalGoogleBusy(WORKSPACE_ID, Set.of("evt_live"), CLOCK);

        verify(occupancyRepository).deleteByReservationId("rsv_stale");
        verify(reservationRepository).deleteById("rsv_stale");
        verify(occupancyRepository, never()).deleteByReservationId("rsv_kept");
        verify(reservationRepository, never()).deleteById("rsv_kept");
        verify(occupancyRepository, never()).deleteByReservationId("rsv_ours");
        verify(reservationRepository, never()).deleteById("rsv_ours");
    }

    @Test
    void deleteExternalBusyFromSourceRemovesGoogleBlocksAndKeepsCaldavAndVisits() {
        BookslotReservation googleBlock = googleBusy("rsv_g", "evt_g", LUNCH_START);
        BookslotReservation caldavBlock = externalBusy("rsv_c", "evt_c", LUNCH_START);
        BookslotReservation visit = new BookslotReservation()
                .setId("rsv_v")
                .setWorkspaceId(WORKSPACE_ID)
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setCalendarOrigin(CalendarOrigin.BOOKSLOT)
                .setExternalSource(ExternalCalendarSource.NONE)
                .setGoogleCalendarEventId("evt_v");
        when(reservationRepository.findByWorkspaceIdAndExternalSource(WORKSPACE_ID, ExternalCalendarSource.GOOGLE))
                .thenReturn(List.of(googleBlock, visit));

        service.deleteExternalBusyFromSource(WORKSPACE_ID, ExternalCalendarSource.GOOGLE);

        verify(occupancyRepository).deleteByReservationId("rsv_g");
        verify(reservationRepository).deleteById("rsv_g");
        verify(occupancyRepository, never()).deleteByReservationId("rsv_c");
        verify(reservationRepository, never()).deleteById("rsv_c");
        verify(occupancyRepository, never()).deleteByReservationId("rsv_v");
        verify(reservationRepository, never()).deleteById("rsv_v");
    }

    @Test
    void putRecurringReplacesInstanceSet() {
        BookslotReservation stale = externalBusy("rsv_old", "series-1", Instant.parse("2026-12-29T10:00:00Z"));
        stale.setRecurrenceMasterUid("series-1");
        when(reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                WORKSPACE_ID, ExternalCalendarSource.CALDAV, "series-1"))
                .thenReturn(new ArrayList<>(List.of(stale)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.putFromCalDav(WORKSPACE_ID, vevent(
                "UID:series-1\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\n"
                        + "SUMMARY:Lunch\r\nRRULE:FREQ=DAILY;COUNT=2\r\n"),
                CLOCK);

        verify(occupancyRepository).deleteByReservationId("rsv_old");
        verify(reservationRepository).deleteById("rsv_old");
        ArgumentCaptor<BookslotReservation> saved = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository, org.mockito.Mockito.times(2)).save(saved.capture());
        assertEquals("series-1", saved.getAllValues().get(0).getRecurrenceMasterUid());
        assertEquals(LUNCH_START, saved.getAllValues().get(0).getStartsAt());
        assertEquals(Instant.parse("2026-12-27T10:00:00Z"), saved.getAllValues().get(1).getStartsAt());
    }

    private static BookslotReservation confirmedVisit(String id) {
        return new BookslotReservation()
                .setId(id)
                .setWorkspaceId(WORKSPACE_ID)
                .setStartsAt(LUNCH_START)
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setCalendarOrigin(CalendarOrigin.BOOKSLOT)
                .setExternalSource(ExternalCalendarSource.NONE)
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot().setDurationMinutes(60));
    }

    private static BookslotReservation externalBusy(String id, String uid, Instant startsAt) {
        return new BookslotReservation()
                .setId(id)
                .setWorkspaceId(WORKSPACE_ID)
                .setStartsAt(startsAt)
                .setStatus(BookslotReservationStatus.BLOCKED)
                .setCalendarOrigin(CalendarOrigin.EXTERNAL)
                .setExternalSource(ExternalCalendarSource.CALDAV)
                .setExternalEventUid(uid);
    }

    private static BookslotReservation googleBusy(String id, String uid, Instant startsAt) {
        return externalBusy(id, uid, startsAt).setExternalSource(ExternalCalendarSource.GOOGLE);
    }

    private static JsonNode googleEvent(String json) {
        try {
            return new ObjectMapper().readTree(json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String vevent(String body) {
        return "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" + body + "END:VEVENT\r\nEND:VCALENDAR";
    }
}
