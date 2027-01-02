package com.panasiuk.pidkati.controller.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.calendar.CalendarLiveHub;
import com.panasiuk.pidkati.service.bookslot.calendar.CalendarTokenService;
import com.panasiuk.pidkati.service.bookslot.calendar.CaldavService;
import com.panasiuk.pidkati.service.bookslot.calendar.ExternalBusyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaldavControllerTest {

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

    private CaldavService service;
    private CaldavFilter filter;
    private CaldavController controller;

    @BeforeEach
    void setUp() {
        service = new CaldavService(
                tokenService,
                workspaceRepository,
                reservationRepository,
                connectionRepository,
                Clock.fixed(Instant.parse("2026-12-26T12:00:00Z"), ZoneOffset.UTC),
                externalBusyService,
                liveHub);
        filter = new CaldavFilter(service);
        controller = new CaldavController(service);
    }

    @Test
    void wellKnown_redirects() {
        ResponseEntity<byte[]> response = controller.wellKnown();
        assertEquals(301, response.getStatusCode().value());
        assertEquals("/caldav/", response.getHeaders().getFirst("Location"));
    }

    @Test
    void filter_postOverridePropfindWithoutAuth_is401() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/caldav/ws1/calendar/");
        request.setRequestURI("/caldav/ws1/calendar/");
        request.addHeader(CaldavFilter.METHOD_OVERRIDE, "PROPFIND");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        assertEquals(401, response.getStatus());
        assertTrue(response.getHeader("WWW-Authenticate").contains("Basic realm=\"Bookslot CalDAV\""));
    }

    @Test
    void filter_propfindWithoutAuth_is401() throws Exception {
        MockHttpServletResponse response = dispatch("PROPFIND", "/caldav/ws1/calendar/", null);
        assertEquals(401, response.getStatus());
        assertTrue(response.getHeader("WWW-Authenticate").contains("Basic realm=\"Bookslot CalDAV\""));
    }

    @Test
    void filter_putForeignUid_is204() throws Exception {
        stubAuth();
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/caldav/ws1/calendar/phone-lunch.ics");
        request.setRequestURI("/caldav/ws1/calendar/phone-lunch.ics");
        request.addHeader("Authorization", basic("salon", "token"));
        request.setContent(("BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nUID:phone-lunch\r\n"
                + "DTSTART:20261226T120000Z\r\nDTEND:20261226T130000Z\r\nEND:VEVENT\r\nEND:VCALENDAR")
                .getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        assertEquals(204, response.getStatus());
    }

    @Test
    void filter_deleteBusy_is204() throws Exception {
        stubAuth();
        MockHttpServletResponse response = dispatch("DELETE", "/caldav/ws1/calendar/phone-lunch.ics", basic("salon", "token"));
        assertEquals(204, response.getStatus());
    }

    @Test
    void filter_mkcalendar_is403WriteDisabled() throws Exception {
        stubAuth();
        MockHttpServletResponse response = dispatch("MKCALENDAR", "/caldav/ws1/calendar/", basic("salon", "token"));
        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("write_disabled"));
    }

    @Test
    void filter_report_includesUid() throws Exception {
        stubAuth();
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(new BookslotReservation()
                        .setId("res_1")
                        .setStatus(BookslotReservationStatus.CONFIRMED)
                        .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                        .setGuestGivenName("Anna")));
        MockHttpServletResponse response = dispatch("REPORT", "/caldav/ws1/calendar/", basic("salon", "token"));
        assertEquals(207, response.getStatus());
        assertTrue(response.getContentAsString().contains("reservation-res_1@bookslot"));
    }

    private void stubAuth() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace()));
        when(tokenService.matches("ws1", "token")).thenReturn(true);
    }

    private MockHttpServletResponse dispatch(String method, String path, String authorization) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        if (authorization != null) {
            request.addHeader("Authorization", authorization);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    private static BookslotWorkspace workspace() {
        return new BookslotWorkspace().setId("ws1").setHostLabel("salon").setIanaTimeZone("UTC");
    }

    private static String basic(String username, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
    }
}
