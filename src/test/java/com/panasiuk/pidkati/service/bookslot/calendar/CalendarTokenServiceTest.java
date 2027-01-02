package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalendarTokenServiceTest {

    @Mock
    private BookslotCalendarConnectionRepository repository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private CalendarTokenService service;

    @BeforeEach
    void setUp() {
        service = new CalendarTokenService(passwordEncoder, repository);
    }

    @Test
    void issue_returnsReadableTokenOnce_andHashesAtRest() {
        when(repository.findById("ws1")).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        CalendarTokenService.IssuedToken issued = service.issue("ws1");
        assertNotNull(issued.plaintext());
        assertTrue(issued.plaintext().length() >= 24);
        assertEquals(1, issued.tokenVersion());
        ArgumentCaptor<BookslotCalendarConnection> cap = ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(repository).save(cap.capture());
        assertNotEquals(issued.plaintext(), cap.getValue().getCaldavTokenHash());
        assertTrue(passwordEncoder.matches(issued.plaintext(), cap.getValue().getCaldavTokenHash()));
    }

    @Test
    void rotate_bumpsVersion_oldTokenFails() {
        BookslotCalendarConnection existing = new BookslotCalendarConnection()
                .setWorkspaceId("ws1")
                .setCaldavTokenHash(passwordEncoder.encode("old-token"))
                .setCaldavTokenVersion(1);
        when(repository.findById("ws1")).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        var issued = service.issue("ws1");
        assertEquals(2, issued.tokenVersion());
        assertFalse(passwordEncoder.matches("old-token", existing.getCaldavTokenHash()));
    }

    @Test
    void matches_acceptsCurrentTokenOnly() {
        String hash = passwordEncoder.encode("secret-token");
        when(repository.findById("ws1")).thenReturn(Optional.of(
                new BookslotCalendarConnection().setWorkspaceId("ws1").setCaldavTokenHash(hash).setCaldavTokenVersion(1)));
        assertTrue(service.matches("ws1", "secret-token"));
        assertFalse(service.matches("ws1", "wrong"));
        assertFalse(service.matches("missing", "secret-token"));
    }

    @Test
    void matches_unknownWorkspace_stillInvokesEncoder_thenReturnsFalse() {
        PasswordEncoder encoderSpy = spy(new BCryptPasswordEncoder());
        service = new CalendarTokenService(encoderSpy, repository);
        when(repository.findById("missing")).thenReturn(Optional.empty());

        assertFalse(service.matches("missing", "any-token"));
        verify(encoderSpy).matches(eq("any-token"), anyString());
    }

    @Test
    void matches_blankHash_stillInvokesEncoder_thenReturnsFalse() {
        PasswordEncoder encoderSpy = spy(new BCryptPasswordEncoder());
        service = new CalendarTokenService(encoderSpy, repository);
        when(repository.findById("ws1")).thenReturn(Optional.of(
                new BookslotCalendarConnection().setWorkspaceId("ws1").setCaldavTokenHash("")));

        assertFalse(service.matches("ws1", "any-token"));
        verify(encoderSpy).matches(eq("any-token"), anyString());
    }

    @Test
    void clear_nullsHashSoOldTokenFails() {
        BookslotCalendarConnection existing = new BookslotCalendarConnection()
                .setWorkspaceId("ws1")
                .setCaldavTokenHash(passwordEncoder.encode("secret-token"))
                .setCaldavTokenVersion(2);
        when(repository.findById("ws1")).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.clear("ws1");

        assertNull(existing.getCaldavTokenHash());
        assertEquals(2, existing.getCaldavTokenVersion());
        assertFalse(service.matches("ws1", "secret-token"));
    }
}
