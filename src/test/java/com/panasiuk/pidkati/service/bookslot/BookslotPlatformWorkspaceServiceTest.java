package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreatePlatformWorkspaceRequest;
import com.panasiuk.pidkati.dto.bookslot.IssueClaimTokenResponse;
import com.panasiuk.pidkati.dto.bookslot.PlatformWorkspaceDto;
import com.panasiuk.pidkati.model.bookslot.BookslotClaimStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceClaim;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceClaimRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotPlatformWorkspaceServiceTest {

    private static final Instant T0 = Instant.parse("2026-11-28T10:00:00Z");

    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotTreatmentRepository treatmentRepository;
    @Mock
    private BookslotWorkspaceClaimRepository claimRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private BookslotWorkspaceContentsPurge workspaceContentsPurge;

    private BookslotPlatformWorkspaceService service;
    private User admin;

    @BeforeEach
    void setUp() {
        BookslotHostLabelService hostLabelService = new BookslotHostLabelService(workspaceRepository);
        service = new BookslotPlatformWorkspaceService(
                workspaceRepository,
                treatmentRepository,
                claimRepository,
                hostLabelService,
                workspaceGuard,
                workspaceContentsPurge,
                Clock.fixed(T0, ZoneOffset.UTC));
        admin = new User();
        admin.setLogin("sam");
        admin.setRoles(List.of("ADMIN"));
        when(workspaceGuard.requireCurrentUser()).thenReturn(admin);
        when(workspaceGuard.isPlatformAdmin(admin)).thenReturn(true);
    }

    @Test
    void create_doesNotBindAdminAndSetsUnclaimed() {
        when(workspaceRepository.existsByHostLabel("marianails")).thenReturn(false);
        when(workspaceRepository.save(any(BookslotWorkspace.class))).thenAnswer(inv -> inv.getArgument(0));

        PlatformWorkspaceDto dto = service.create(new CreatePlatformWorkspaceRequest()
                .setHostLabel("MariaNails")
                .setDefaultCurrency("UAH")
                .setDisplayName("Maria Nails")
                .setCity("Kyiv"));

        ArgumentCaptor<BookslotWorkspace> captor = ArgumentCaptor.forClass(BookslotWorkspace.class);
        verify(workspaceRepository).save(captor.capture());
        BookslotWorkspace saved = captor.getValue();
        assertEquals("ws_marianails", saved.getId());
        assertEquals(BookslotClaimStatus.UNCLAIMED, saved.getClaimStatus());
        assertEquals("sam", saved.getProvisionedByUserId());
        assertFalse(saved.isPublished());
        assertNull(saved.getOwnerUserId());
        assertEquals(7, saved.getWeeklyHours().size());
        assertEquals("09:00", saved.getWeeklyHours().get(0).getOpensAt());
        assertEquals("18:00", saved.getWeeklyHours().get(4).getClosesAt());
        assertFalse(saved.getWeeklyHours().get(0).isClosed());
        assertTrue(saved.getWeeklyHours().get(5).isClosed());
        assertTrue(saved.getWeeklyHours().get(6).isClosed());
        assertEquals("marianails", dto.getWorkspace().getHostLabel());
        assertEquals(Boolean.FALSE, saved.getHeroTaglineEnabled());
        assertFalse(saved.heroTaglineIsEnabled());
        verify(workspaceGuard, never()).workspaceIdFromUser(any());
    }

    @Test
    void create_rejectsNonAdmin() {
        when(workspaceGuard.isPlatformAdmin(admin)).thenReturn(false);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.create(new CreatePlatformWorkspaceRequest().setHostLabel("marianails")));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void issueToken_rotatesPreviousLiveToken() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws_marianails")
                .setHostLabel("marianails")
                .setClaimStatus(BookslotClaimStatus.UNCLAIMED)
                .setProvisionedByUserId("sam");
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));
        BookslotWorkspaceClaim old = new BookslotWorkspaceClaim()
                .setId("clm_old")
                .setWorkspaceId("ws_marianails")
                .setIssuedToken("oldtoken")
                .setExpiresAt(T0.plusSeconds(3600));
        when(claimRepository.findByWorkspaceIdAndConsumedAtIsNullOrderByExpiresAtDesc("ws_marianails"))
                .thenReturn(List.of(old));
        when(claimRepository.save(any(BookslotWorkspaceClaim.class))).thenAnswer(inv -> inv.getArgument(0));

        IssueClaimTokenResponse issued = service.issueToken("ws_marianails");

        assertEquals(64, issued.getToken().length());
        assertEquals(T0.plus(BookslotPlatformWorkspaceService.CLAIM_TTL), issued.getExpiresAt());
        assertEquals(T0, old.getConsumedAt());
        assertNull(old.getIssuedToken());
    }

    @Test
    void issueToken_rejectsClaimedWorkspace() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setClaimStatus(BookslotClaimStatus.CLAIMED)));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.issueToken("ws_marianails"));
        assertEquals("already_claimed", ex.getReason());
    }

    @Test
    void publish_doesNotRequireOwnerResponsibility() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws_marianails")
                .setHostLabel("marianails")
                .setPublished(false)
                .setClaimStatus(BookslotClaimStatus.UNCLAIMED);
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));
        BookslotTreatment treatment = new BookslotTreatment()
                .setId("trt_1")
                .setWorkspaceId("ws_marianails")
                .setTitlesByLocale(Map.of("en", "Gel"))
                .setPriceMinorUnits(65000)
                .setPublished(false);
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws_marianails")).thenReturn(List.of(treatment));
        when(workspaceRepository.save(any(BookslotWorkspace.class))).thenAnswer(inv -> inv.getArgument(0));
        when(treatmentRepository.save(any(BookslotTreatment.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.publish("ws_marianails");

        assertTrue(response.isPublished());
        assertTrue(workspace.isPublished());
        assertNull(workspace.getContentResponsibilityAcceptedAt());
        verify(treatmentRepository).save(treatment);
        assertTrue(treatment.isPublished());
    }

    @Test
    void deleteUnclaimed_purgesWorkspaceContents() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setClaimStatus(BookslotClaimStatus.UNCLAIMED)));

        service.deleteUnclaimed("ws_marianails");

        verify(workspaceContentsPurge).purge("ws_marianails");
    }

    @Test
    void deleteUnclaimed_rejectsClaimedWorkspace() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setClaimStatus(BookslotClaimStatus.CLAIMED)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.deleteUnclaimed("ws_marianails"));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("already_claimed", ex.getReason());
        verify(workspaceContentsPurge, never()).purge(any());
    }

    @Test
    void deleteUnclaimed_rejectsNonAdmin() {
        when(workspaceGuard.isPlatformAdmin(admin)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.deleteUnclaimed("ws_marianails"));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(workspaceContentsPurge, never()).purge(any());
    }
}
