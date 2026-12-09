package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotSecurityAuditEvent;
import com.panasiuk.pidkati.repository.bookslot.BookslotSecurityAuditRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BookslotSecurityAuditServiceTest {

    @Mock
    private BookslotSecurityAuditRepository repo;
    @Mock
    private KeyedHourlyRateLimiter limiter;

    private BookslotSecurityAuditService service;

    @BeforeEach
    void setUp() {
        service = new BookslotSecurityAuditService(repo, limiter);
    }

    @Test
    void recordDelete_persistsActorAndResource() {
        service.recordDelete("maria", "unknown", "DELETE_TREATMENT", "treatment", "t1", "ws_a", null);
        ArgumentCaptor<BookslotSecurityAuditEvent> cap = ArgumentCaptor.forClass(BookslotSecurityAuditEvent.class);
        verify(repo).save(cap.capture());
        assertEquals("maria", cap.getValue().getActorLogin());
        assertEquals("t1", cap.getValue().getResourceId());
    }

    @Test
    void compactSnapshot_writesIdAndWorkspace() {
        String json = BookslotSecurityAuditService.compactSnapshot(Map.of(
                "id", "t1",
                "workspaceId", "ws_a",
                "titles", Map.of("en", "Manicure")));
        assertTrue(json.contains("t1"));
        assertTrue(json.contains("ws_a"));
        assertTrue(json.contains("Manicure"));
    }

    @Test
    void recordDelete_stopsWhenRateLimited() {
        doThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "rate_limited"))
                .when(limiter).check("maria");
        assertThrows(ResponseStatusException.class, () ->
                service.recordDelete("maria", "unknown", "DELETE_TREATMENT", "treatment", "t1", "ws_a", null));
        verify(repo, never()).save(any());
    }
}
