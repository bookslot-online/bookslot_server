package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.OnboardingWorkspaceResponse;
import com.panasiuk.pidkati.dto.bookslot.PublicClaimDto;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.bookslot.BookslotClaimStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceClaim;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceClaimRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotClaimServiceTest {

    private static final Instant T0 = Instant.parse("2026-11-28T10:00:00Z");
    private static final Instant ACCEPTED_AT = Instant.parse("2026-11-28T10:00:01Z");
    private static final String RAW = "aa".repeat(32);

    @Mock
    private BookslotWorkspaceClaimRepository claimRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthSessionService authSessionService;
    @Mock
    private BookslotBillingService billingService;
    @Mock
    private HttpServletRequest httpRequest;

    private BookslotClaimService service;
    private User prospect;
    private BookslotWorkspace workspace;
    private BookslotWorkspaceClaim claim;

    @BeforeEach
    void setUp() {
        service = new BookslotClaimService(
                claimRepository,
                workspaceRepository,
                workspaceGuard,
                userRepository,
                authSessionService,
                billingService,
                Clock.fixed(T0, ZoneOffset.UTC));
        prospect = new User();
        prospect.setLogin("maria");
        prospect.setRoles(List.of("USER"));
        prospect.setParameters(new HashMap<>());
        workspace = new BookslotWorkspace()
                .setId("ws_marianails")
                .setHostLabel("marianails")
                .setTitlesByLocale(Map.of("uk", "Maria Nails"))
                .setPublished(true)
                .setClaimStatus(BookslotClaimStatus.UNCLAIMED);
        claim = new BookslotWorkspaceClaim()
                .setId("clm_1")
                .setWorkspaceId("ws_marianails")
                .setTokenHash(BookslotClaimTokens.sha256Hex(RAW))
                .setIssuedToken(RAW)
                .setExpiresAt(T0.plusSeconds(3600));
    }

    @Test
    void inspect_invalidUnknownToken() {
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.empty());
        PublicClaimDto dto = service.inspect(RAW);
        assertEquals(BookslotClaimService.STATUS_INVALID, dto.getStatus());
    }

    @Test
    void inspect_expired() {
        claim.setExpiresAt(T0.minusSeconds(1));
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));
        PublicClaimDto dto = service.inspect(RAW);
        assertEquals(BookslotClaimService.STATUS_EXPIRED, dto.getStatus());
        assertEquals("marianails", dto.getHostLabel());
    }

    @Test
    void claim_bindsProspectStartsTrialAndDoesNotBindAdminPath() {
        when(workspaceGuard.requireCurrentUser()).thenReturn(prospect);
        when(workspaceGuard.isPlatformAdmin(prospect)).thenReturn(false);
        when(workspaceGuard.workspaceIdFromUser(prospect)).thenReturn(null);
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(claimRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        AuthSessionContext ctx = new AuthSessionContext().setDeviceId("device-1");
        when(authSessionService.resolveContext(httpRequest)).thenReturn(ctx);
        AuthResponseDTO session = new AuthResponseDTO();
        session.setAccessToken(null);
        when(authSessionService.createSession(eq(prospect), eq(ctx), any(), any())).thenReturn(session);

        OnboardingWorkspaceResponse response = service.claim(RAW, ACCEPTED_AT, httpRequest);

        assertNull(response.getAccessToken());
        assertEquals(BookslotClaimStatus.CLAIMED, workspace.getClaimStatus());
        assertEquals("maria", workspace.getOwnerUserId());
        assertEquals(ACCEPTED_AT, workspace.getContentResponsibilityAcceptedAt());
        assertEquals("ws_marianails", prospect.getParameters().get("workspaceId"));
        assertTrue(prospect.getRoles().contains("SALON_OWNER"));
        assertNull(claim.getIssuedToken());
        assertEquals(T0, claim.getConsumedAt());
        verify(billingService).startTrialIfAbsent(workspace);
        var order = inOrder(claimRepository, workspaceRepository);
        order.verify(claimRepository).save(claim);
        order.verify(workspaceRepository).save(workspace);
    }

    @Test
    void inspect_rotatedConsumedToken_isInvalidNotClaimed() {
        claim.setConsumedAt(T0);
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));

        PublicClaimDto dto = service.inspect(RAW);

        assertEquals(BookslotClaimService.STATUS_INVALID, dto.getStatus());
        assertEquals("marianails", dto.getHostLabel());
    }

    @Test
    void claim_rotatedConsumedToken_isTokenInvalid() {
        claim.setConsumedAt(T0);
        when(workspaceGuard.requireCurrentUser()).thenReturn(prospect);
        when(workspaceGuard.isPlatformAdmin(prospect)).thenReturn(false);
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.claim(RAW, ACCEPTED_AT, httpRequest));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("token_invalid", ex.getReason());
        verify(workspaceRepository, never()).save(any());
        verify(billingService, never()).startTrialIfAbsent(any());
    }

    @Test
    void inspect_consumedTokenWhenWorkspaceClaimed_isClaimed() {
        claim.setConsumedAt(T0);
        workspace.setClaimStatus(BookslotClaimStatus.CLAIMED);
        workspace.setOwnerUserId("maria");
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));

        PublicClaimDto dto = service.inspect(RAW);

        assertEquals(BookslotClaimService.STATUS_CLAIMED, dto.getStatus());
    }

    @Test
    void claim_secondCallerAfterConsume_alreadyClaimed() {
        claim.setConsumedAt(T0);
        workspace.setClaimStatus(BookslotClaimStatus.CLAIMED);
        workspace.setOwnerUserId("first-winner");
        when(workspaceGuard.requireCurrentUser()).thenReturn(prospect);
        when(workspaceGuard.isPlatformAdmin(prospect)).thenReturn(false);
        when(workspaceGuard.workspaceIdFromUser(prospect)).thenReturn(null);
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.claim(RAW, ACCEPTED_AT, httpRequest));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("already_claimed", ex.getReason());
        assertEquals("first-winner", workspace.getOwnerUserId());
        verify(workspaceRepository, never()).save(any());
        verify(billingService, never()).startTrialIfAbsent(any());
    }

    @Test
    void claim_sameOwnerRetry_returnsJwtWithoutRebinding() {
        claim.setConsumedAt(T0);
        workspace.setClaimStatus(BookslotClaimStatus.CLAIMED);
        workspace.setOwnerUserId("maria");
        when(workspaceGuard.requireCurrentUser()).thenReturn(prospect);
        when(workspaceGuard.isPlatformAdmin(prospect)).thenReturn(false);
        when(workspaceGuard.workspaceIdFromUser(prospect)).thenReturn("ws_marianails");
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));
        AuthSessionContext ctx = new AuthSessionContext().setDeviceId("device-1");
        when(authSessionService.resolveContext(httpRequest)).thenReturn(ctx);
        AuthResponseDTO session = new AuthResponseDTO();
        session.setAccessToken(null);
        when(authSessionService.createSession(eq(prospect), eq(ctx), any(), any())).thenReturn(session);

        OnboardingWorkspaceResponse response = service.claim(RAW, ACCEPTED_AT, httpRequest);

        assertNull(response.getAccessToken());
        assertEquals("maria", workspace.getOwnerUserId());
        verify(workspaceRepository, never()).save(any());
        verify(billingService, never()).startTrialIfAbsent(any());
    }

    @Test
    void claim_doesNotOverwriteOwnerWhenWorkspaceClaimedAfterConsume() {
        BookslotWorkspace claimedByOther = new BookslotWorkspace()
                .setId("ws_marianails")
                .setHostLabel("marianails")
                .setPublished(true)
                .setClaimStatus(BookslotClaimStatus.CLAIMED)
                .setOwnerUserId("first-winner");
        when(workspaceGuard.requireCurrentUser()).thenReturn(prospect);
        when(workspaceGuard.isPlatformAdmin(prospect)).thenReturn(false);
        when(workspaceGuard.workspaceIdFromUser(prospect)).thenReturn(null);
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails"))
                .thenReturn(Optional.of(workspace))
                .thenReturn(Optional.of(claimedByOther));
        when(claimRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.claim(RAW, ACCEPTED_AT, httpRequest));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("already_claimed", ex.getReason());
        assertEquals("first-winner", claimedByOther.getOwnerUserId());
        assertEquals(BookslotClaimStatus.UNCLAIMED, workspace.getClaimStatus());
        verify(workspaceRepository, never()).save(any());
        verify(billingService, never()).startTrialIfAbsent(any());
    }

    @Test
    void claim_rejectsUserWhoAlreadyOwnsAWorkspace() {
        when(workspaceGuard.requireCurrentUser()).thenReturn(prospect);
        when(workspaceGuard.isPlatformAdmin(prospect)).thenReturn(false);
        when(workspaceGuard.workspaceIdFromUser(prospect)).thenReturn("ws_other");
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.claim(RAW, ACCEPTED_AT, httpRequest));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("workspace_already_exists", ex.getReason());
        verify(billingService, never()).startTrialIfAbsent(any());
    }

    @Test
    void claim_withoutResponsibility_returns400() {
        when(workspaceGuard.requireCurrentUser()).thenReturn(prospect);
        when(workspaceGuard.isPlatformAdmin(prospect)).thenReturn(false);
        when(workspaceGuard.workspaceIdFromUser(prospect)).thenReturn(null);
        when(claimRepository.findByTokenHash(BookslotClaimTokens.sha256Hex(RAW))).thenReturn(Optional.of(claim));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.claim(RAW, null, httpRequest));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("content_responsibility_required", ex.getReason());
        assertNull(claim.getConsumedAt());
        verify(workspaceRepository, never()).save(any());
        verify(billingService, never()).startTrialIfAbsent(any());
    }

    @Test
    void claim_forbidsPlatformAdmin() {
        when(workspaceGuard.requireCurrentUser()).thenReturn(prospect);
        when(workspaceGuard.isPlatformAdmin(prospect)).thenReturn(true);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.claim(RAW, ACCEPTED_AT, httpRequest));
        assertEquals("claim_forbidden_for_admin", ex.getReason());
    }

    private static void assertTrue(boolean value) {
        org.junit.jupiter.api.Assertions.assertTrue(value);
    }
}
