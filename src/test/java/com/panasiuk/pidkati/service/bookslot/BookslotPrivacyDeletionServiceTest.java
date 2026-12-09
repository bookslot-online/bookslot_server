package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PrivacyDeletionRequestDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPrivacyDeletionRequest;
import com.panasiuk.pidkati.repository.bookslot.BookslotPrivacyDeletionRequestRepository;
import com.panasiuk.pidkati.service.email.EmailService;
import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotPrivacyDeletionServiceTest {

    private static final Instant T0 = Instant.parse("2026-12-09T12:00:00Z");

    @Mock
    private BookslotPrivacyDeletionRequestRepository repository;
    @Mock
    private EmailService emailService;

    private AdjustableClock clock;
    private BookslotPrivacyDeletionService service;

    @BeforeEach
    void setUp() {
        clock = new AdjustableClock(T0);
        service = new BookslotPrivacyDeletionService(repository, emailService, clock);
    }

    @Test
    void submit_rejectsBlankPhone() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.submit(new PrivacyDeletionRequestDto().setPhone("  "), "1.1.1.1"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void submit_persistsCreatedAtAndEmailsSupport() throws Exception {
        when(repository.save(any())).thenAnswer(inv -> {
            BookslotPrivacyDeletionRequest doc = inv.getArgument(0);
            return doc.setId("del_1");
        });

        var result = service.submit(
                new PrivacyDeletionRequestDto()
                        .setHostLabel("velvetnails")
                        .setPhone("+380501112233")
                        .setName("Anna")
                        .setMessage("Please delete my bookings"),
                "203.0.113.9");

        assertEquals("del_1", result.getId());
        assertEquals(T0, result.getCreatedAt());

        ArgumentCaptor<BookslotPrivacyDeletionRequest> saved = ArgumentCaptor.forClass(BookslotPrivacyDeletionRequest.class);
        verify(repository).save(saved.capture());
        assertEquals("+380501112233", saved.getValue().getPhone());
        assertEquals("velvetnails", saved.getValue().getHostLabel());
        assertEquals(T0, saved.getValue().getCreatedAt());
        assertEquals("203.0.113.9", saved.getValue().getClientIp());

        ArgumentCaptor<EmailRequest> email = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailService).sendEmail(email.capture());
        assertEquals("support@bookslot.online", email.getValue().to());
        assertNotNull(email.getValue().subject());
    }

    @Test
    void submit_escapesScriptInMessageHtmlContent() throws Exception {
        when(repository.save(any())).thenAnswer(inv -> ((BookslotPrivacyDeletionRequest) inv.getArgument(0)).setId("del_xss"));

        service.submit(
                new PrivacyDeletionRequestDto()
                        .setPhone("+38050")
                        .setMessage("</pre><script>alert(1)</script>"),
                "1.1.1.1");

        ArgumentCaptor<EmailRequest> email = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailService).sendEmail(email.capture());
        assertFalse(email.getValue().htmlContent().contains("</pre><script>"));
    }

    @Test
    void submit_persistsWhenEmailFails() throws Exception {
        when(repository.save(any())).thenAnswer(inv -> ((BookslotPrivacyDeletionRequest) inv.getArgument(0)).setId("del_2"));
        doThrow(new RuntimeException("smtp down")).when(emailService).sendEmail(any());

        var result = service.submit(new PrivacyDeletionRequestDto().setPhone("+38050"), "1.1.1.1");
        assertEquals("del_2", result.getId());
        verify(repository).save(any());
    }

    @Test
    void submit_rateLimitsTenthPlusOnePerIp() {
        when(repository.save(any())).thenAnswer(inv -> ((BookslotPrivacyDeletionRequest) inv.getArgument(0)).setId("x"));
        PrivacyDeletionRequestDto body = new PrivacyDeletionRequestDto().setPhone("+38050");
        for (int i = 0; i < 10; i++) {
            service.submit(body, "10.0.0.1");
        }
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.submit(body, "10.0.0.1"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        assertEquals("rate_limited", ex.getReason());
        service.submit(body, "10.0.0.2");
        clock.advance(Duration.ofHours(1).plusSeconds(1));
        service.submit(body, "10.0.0.1");
    }

    private static final class AdjustableClock extends Clock {
        private Instant instant;

        AdjustableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
