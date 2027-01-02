package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PatronAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPatron;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotPatronRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotPatronServiceTest {

    @Mock
    private BookslotPatronRepository patronRepository;
    @Mock
    private BookslotReservationRepository reservationRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private BookslotSecurityAuditService auditService;

    private BookslotPatronService service;

    @BeforeEach
    void setUp() {
        service = new BookslotPatronService(
                patronRepository, reservationRepository, workspaceRepository, workspaceGuard, auditService);
    }

    @Test
    void create_withoutStaffConsent_returns400() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.create(new PatronAdminDto()
                        .setWorkspaceId("ws")
                        .setGivenName("Olena")
                        .setPhoneE164("+420111")));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("staff_consent_required", ex.getReason());
        verify(patronRepository, never()).save(any());
    }

    @Test
    void create_withBlankStaffConsent_returns400() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.create(new PatronAdminDto()
                        .setWorkspaceId("ws")
                        .setGivenName("Olena")
                        .setPhoneE164("+420111")
                        .setStaffAttestedConsentAt("   ")));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("staff_consent_required", ex.getReason());
        verify(patronRepository, never()).save(any());
    }

    @Test
    void create_storesStaffAttestedConsentAt() {
        Instant attested = Instant.parse("2026-12-09T12:00:00Z");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(new BookslotWorkspace().setId("ws")));
        when(patronRepository.findByWorkspaceIdAndPhoneE164("ws", "+420111")).thenReturn(Optional.empty());
        when(patronRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PatronAdminDto saved = service.create(new PatronAdminDto()
                .setWorkspaceId("ws")
                .setGivenName("Olena")
                .setPhoneE164("+420111")
                .setStaffAttestedConsentAt(attested.toString()));

        ArgumentCaptor<BookslotPatron> cap = ArgumentCaptor.forClass(BookslotPatron.class);
        verify(patronRepository).save(cap.capture());
        assertEquals(attested, cap.getValue().getStaffAttestedConsentAt());
        assertEquals(attested.toString(), saved.getStaffAttestedConsentAt());
    }

    @Test
    void patch_updatesPhoneWhenUnique() {
        BookslotPatron patron = new BookslotPatron()
                .setId("ptr_1")
                .setWorkspaceId("ws")
                .setGivenName("Denys")
                .setPhoneE164("+420111");
        when(patronRepository.findById("ptr_1")).thenReturn(Optional.of(patron));
        when(patronRepository.findByWorkspaceIdAndPhoneE164("ws", "+420222")).thenReturn(Optional.empty());
        when(patronRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PatronAdminDto updated = service.patch("ptr_1", new PatronAdminDto().setPhoneE164("+420 222"));
        assertEquals("+420222", updated.getPhoneE164());
    }

    @Test
    void patch_rejectsDuplicatePhone() {
        BookslotPatron patron = new BookslotPatron().setId("ptr_1").setWorkspaceId("ws").setPhoneE164("+420111");
        BookslotPatron other = new BookslotPatron().setId("ptr_2").setWorkspaceId("ws").setPhoneE164("+420222");
        when(patronRepository.findById("ptr_1")).thenReturn(Optional.of(patron));
        when(patronRepository.findByWorkspaceIdAndPhoneE164("ws", "+420222")).thenReturn(Optional.of(other));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.patch("ptr_1", new PatronAdminDto().setPhoneE164("+420222")));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void delete_removesPatron() {
        BookslotPatron patron = new BookslotPatron().setId("ptr_1").setWorkspaceId("ws");
        when(patronRepository.findById("ptr_1")).thenReturn(Optional.of(patron));
        when(workspaceGuard.requireCurrentUser()).thenReturn(new User().setLogin("maria"));
        service.delete("ptr_1");
        verify(patronRepository).deleteById("ptr_1");
    }

    @Test
    void delete_skipsRepositoryWhenWorkspaceForbidden() {
        BookslotPatron existing = new BookslotPatron().setId("t1").setWorkspaceId("ws_other");
        when(patronRepository.findById("t1")).thenReturn(Optional.of(existing));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "workspace_forbidden"))
                .when(workspaceGuard).assertCanAccessWorkspace("ws_other");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.delete("t1"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(patronRepository, never()).deleteById("t1");
    }

    @Test
    void list_attachesVisitCountAndLastAndNextVisit() {
        BookslotPatron patron = new BookslotPatron()
                .setId("ptr_1")
                .setWorkspaceId("ws")
                .setGivenName("Olena")
                .setFamilyName("")
                .setPhoneE164("+420111");
        when(patronRepository.findByWorkspaceIdOrderByFamilyNameAscGivenNameAsc("ws"))
                .thenReturn(List.of(patron));
        Instant last = Instant.parse("2026-01-10T10:00:00Z");
        Instant next = Instant.parse("2099-06-01T10:00:00Z");
        when(reservationRepository.findByWorkspaceId("ws")).thenReturn(List.of(
                new BookslotReservation()
                        .setWorkspaceId("ws")
                        .setPatronId("ptr_1")
                        .setGuestPhone("+420111")
                        .setStartsAt(last)
                        .setStatus(BookslotReservationStatus.CONFIRMED),
                new BookslotReservation()
                        .setWorkspaceId("ws")
                        .setPatronId("ptr_1")
                        .setGuestPhone("+420111")
                        .setStartsAt(next)
                        .setStatus(BookslotReservationStatus.PENDING),
                new BookslotReservation()
                        .setWorkspaceId("ws")
                        .setPatronId("ptr_1")
                        .setGuestPhone("+420111")
                        .setStartsAt(Instant.parse("2026-02-01T10:00:00Z"))
                        .setStatus(BookslotReservationStatus.CANCELLED)
        ));

        PatronAdminDto dto = service.list("ws").get(0);
        assertEquals(2, dto.getVisitCount());
        assertEquals(last.toString(), dto.getLastVisitAt());
        assertEquals(next.toString(), dto.getNextVisitAt());
    }

    @Test
    void list_zeroVisitsWhenOnlyCancelled() {
        BookslotPatron patron = new BookslotPatron()
                .setId("ptr_1")
                .setWorkspaceId("ws")
                .setPhoneE164("+420111");
        when(patronRepository.findByWorkspaceIdOrderByFamilyNameAscGivenNameAsc("ws"))
                .thenReturn(List.of(patron));
        when(reservationRepository.findByWorkspaceId("ws")).thenReturn(List.of(
                new BookslotReservation()
                        .setPatronId("ptr_1")
                        .setStartsAt(Instant.parse("2026-01-10T10:00:00Z"))
                        .setStatus(BookslotReservationStatus.CANCELLED)
        ));

        PatronAdminDto dto = service.list("ws").get(0);
        assertEquals(0, dto.getVisitCount());
        assertNull(dto.getLastVisitAt());
        assertNull(dto.getNextVisitAt());
    }

    @Test
    void upsertFromGuest_setsLocaleOnCreate() {
        when(patronRepository.findByWorkspaceIdAndPhoneE164("ws", "+420111")).thenReturn(Optional.empty());
        when(patronRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.upsertFromGuest("ws", "Anna", "Nová", "+420111", "cs");

        ArgumentCaptor<BookslotPatron> cap = ArgumentCaptor.forClass(BookslotPatron.class);
        verify(patronRepository).save(cap.capture());
        assertEquals("cs", cap.getValue().getLocale());
    }

    @Test
    void upsertFromGuest_fillsLocaleWhenBlank() {
        BookslotPatron existing = new BookslotPatron()
                .setId("ptr_1")
                .setWorkspaceId("ws")
                .setPhoneE164("+420111");
        when(patronRepository.findByWorkspaceIdAndPhoneE164("ws", "+420111")).thenReturn(Optional.of(existing));
        when(patronRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.upsertFromGuest("ws", "Anna", "Nová", "+420111", "uk");

        assertEquals("uk", existing.getLocale());
    }

    @Test
    void upsertFromGuest_doesNotOverwriteExistingLocale() {
        BookslotPatron existing = new BookslotPatron()
                .setId("ptr_1")
                .setWorkspaceId("ws")
                .setPhoneE164("+420111")
                .setLocale("de");
        when(patronRepository.findByWorkspaceIdAndPhoneE164("ws", "+420111")).thenReturn(Optional.of(existing));
        when(patronRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.upsertFromGuest("ws", "Anna", "Nová", "+420111", "cs");

        assertEquals("de", existing.getLocale());
    }

    @Test
    void patch_updatesLocale() {
        BookslotPatron patron = new BookslotPatron()
                .setId("ptr_1")
                .setWorkspaceId("ws")
                .setGivenName("Denys")
                .setPhoneE164("+420111")
                .setLocale("uk");
        when(patronRepository.findById("ptr_1")).thenReturn(Optional.of(patron));
        when(patronRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PatronAdminDto updated = service.patch("ptr_1", new PatronAdminDto().setLocale("en"));
        assertEquals("en", updated.getLocale());
    }
}
