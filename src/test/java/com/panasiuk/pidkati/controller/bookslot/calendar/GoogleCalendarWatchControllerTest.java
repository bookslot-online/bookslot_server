package com.panasiuk.pidkati.controller.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.service.bookslot.calendar.GoogleCalendarInboundSync;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarWatchControllerTest {

    private static final String CHANNEL_ID = "channel-1";
    private static final String TOKEN = "plain-channel-token";

    @Mock
    private BookslotCalendarConnectionRepository connectionRepository;
    @Mock
    private GoogleCalendarInboundSync inboundSync;

    private PasswordEncoder passwordEncoder;
    private AtomicInteger executorRuns;
    private TaskExecutor executor;
    private GoogleCalendarWatchController controller;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        executorRuns = new AtomicInteger();
        executor = runnable -> {
            executorRuns.incrementAndGet();
            runnable.run();
        };
        controller = new GoogleCalendarWatchController(
                connectionRepository,
                passwordEncoder,
                inboundSync,
                executor);
    }

    @Test
    void wrongToken_returns401AndDoesNotSync() {
        when(connectionRepository.findByGoogleChannelId(CHANNEL_ID)).thenReturn(Optional.of(connected()));

        ResponseEntity<Void> response = controller.notify(CHANNEL_ID, "wrong-token", "exists");

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        verify(inboundSync, never()).sync(any());
        assertEquals(0, executorRuns.get());
    }

    @Test
    void unknownChannel_returns401AndDoesNotSync() {
        when(connectionRepository.findByGoogleChannelId(CHANNEL_ID)).thenReturn(Optional.empty());

        ResponseEntity<Void> response = controller.notify(CHANNEL_ID, TOKEN, "exists");

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        verify(inboundSync, never()).sync(any());
        assertEquals(0, executorRuns.get());
    }

    @Test
    void syncHandshake_returns200AndDoesNotSync() {
        when(connectionRepository.findByGoogleChannelId(CHANNEL_ID)).thenReturn(Optional.of(connected()));

        ResponseEntity<Void> response = controller.notify(CHANNEL_ID, TOKEN, "sync");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(inboundSync, never()).sync(any());
        assertEquals(0, executorRuns.get());
    }

    @Test
    void exists_returns200AndRunsInboundSyncOnExecutor() {
        when(connectionRepository.findByGoogleChannelId(CHANNEL_ID)).thenReturn(Optional.of(connected()));

        ResponseEntity<Void> response = controller.notify(CHANNEL_ID, TOKEN, "exists");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, executorRuns.get());
        verify(inboundSync).sync("ws");
    }

    private BookslotCalendarConnection connected() {
        return new BookslotCalendarConnection()
                .setWorkspaceId("ws")
                .setGoogleChannelId(CHANNEL_ID)
                .setGoogleChannelTokenHash(passwordEncoder.encode(TOKEN))
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED);
    }
}
