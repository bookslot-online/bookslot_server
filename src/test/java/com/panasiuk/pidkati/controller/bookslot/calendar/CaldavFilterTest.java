package com.panasiuk.pidkati.controller.bookslot.calendar;

import com.panasiuk.pidkati.service.bookslot.calendar.CaldavService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CaldavFilterTest {

    private static final int OVER_CAP = 300000;

    @Mock
    private CaldavService caldavService;

    private CaldavFilter filter;

    @BeforeEach
    void setUp() {
        filter = new CaldavFilter(caldavService);
    }

    @Test
    void contentLengthOverMax_is413WithoutCallingService() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/caldav/ws1/calendar/foo.ics");
        request.setRequestURI("/caldav/ws1/calendar/foo.ics");
        request.addHeader("Content-Length", String.valueOf(OVER_CAP));
        request.setContent(new byte[1]);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(413, response.getStatus());
        verify(caldavService, never()).handle(any(), any(), any(), any(), any());
    }

    @Test
    void bodyOverMax_is413WithoutCallingService() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/caldav/ws1/calendar/foo.ics");
        request.setRequestURI("/caldav/ws1/calendar/foo.ics");
        request.addHeader("Content-Length", "100");
        request.setContent(new byte[OVER_CAP]);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(413, response.getStatus());
        verify(caldavService, never()).handle(any(), any(), any(), any(), any());
    }
}
