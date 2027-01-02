package com.panasiuk.pidkati.service.bookslot.calendar;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class CalendarLiveHubTest {

    @Test
    void subscribe_blankWorkspaceCompletesImmediately() {
        CalendarLiveHub hub = new CalendarLiveHub();

        SseEmitter emitter = hub.subscribe("  ");

        assertNotNull(emitter);
        assertEquals(0, hub.listenerCount("  "));
    }

    @Test
    void subscribe_tracksListener() {
        CalendarLiveHub hub = new CalendarLiveHub();

        hub.subscribe("ws");

        assertEquals(1, hub.listenerCount("ws"));
        assertEquals(0, hub.listenerCount("other"));
    }

    @Test
    void notifyWorkspace_withNoListenersDoesNotThrow() {
        CalendarLiveHub hub = new CalendarLiveHub();

        assertDoesNotThrow(() -> hub.notifyWorkspace("ws"));
        assertDoesNotThrow(() -> hub.notifyWorkspace(""));
    }
}
