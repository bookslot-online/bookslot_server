package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.ContentReportRequestDto;
import com.panasiuk.pidkati.model.bookslot.BookslotContentReport;
import com.panasiuk.pidkati.repository.bookslot.BookslotContentReportRepository;
import com.panasiuk.pidkati.service.email.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotContentReportServiceTest {

    private static final Instant T0 = Instant.parse("2026-12-09T12:00:00Z");

    @Mock
    private BookslotContentReportRepository repository;
    @Mock
    private EmailService emailService;

    private BookslotContentReportService service;

    @BeforeEach
    void setUp() {
        service = new BookslotContentReportService(
                repository,
                emailService,
                Clock.fixed(T0, ZoneOffset.UTC));
    }

    @Test
    void submit_rejectsBlankEmailOrDetailsOrKind() {
        ContentReportRequestDto missingEmail = valid().setEmail(" ");
        ContentReportRequestDto missingDetails = valid().setDetails("");
        ContentReportRequestDto missingKind = valid().setKind(null);
        ContentReportRequestDto badKind = valid().setKind("spam");

        for (ContentReportRequestDto body : new ContentReportRequestDto[]{missingEmail, missingDetails, missingKind, badKind}) {
            ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.submit(body, "1.1.1.1"));
            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        }
        verify(repository, never()).save(any());
    }

    @Test
    void submit_persistsWithoutUnpublishing() throws Exception {
        when(repository.save(any())).thenAnswer(inv -> ((BookslotContentReport) inv.getArgument(0)).setId("rep_1"));

        var result = service.submit(valid(), "198.51.100.4");
        assertEquals("rep_1", result.getId());
        assertEquals(T0, result.getCreatedAt());

        ArgumentCaptor<BookslotContentReport> saved = ArgumentCaptor.forClass(BookslotContentReport.class);
        verify(repository).save(saved.capture());
        assertEquals("copyright", saved.getValue().getKind());
        assertEquals("guest@example.com", saved.getValue().getEmail());
        assertEquals(T0, saved.getValue().getCreatedAt());
        verify(emailService).sendEmail(any());
    }

    @Test
    void submit_rateLimitsEleventhPostFromSameIp() {
        when(repository.save(any())).thenAnswer(inv -> ((BookslotContentReport) inv.getArgument(0)).setId("r"));
        ContentReportRequestDto body = valid();
        for (int i = 0; i < 10; i++) {
            service.submit(body, "10.0.0.8");
        }
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.submit(body, "10.0.0.8"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        assertEquals("rate_limited", ex.getReason());
    }

    private static ContentReportRequestDto valid() {
        return new ContentReportRequestDto()
                .setHostLabel("velvetnails")
                .setUrl("https://velvetnails.bookslot.online/")
                .setKind("copyright")
                .setEmail("guest@example.com")
                .setDetails("This photo is mine");
    }
}
