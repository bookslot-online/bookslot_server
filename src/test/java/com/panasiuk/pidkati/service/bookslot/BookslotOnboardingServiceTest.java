package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateOnboardingWorkspaceRequest;
import com.panasiuk.pidkati.dto.bookslot.OnboardingWorkspaceResponse;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotOnboardingServiceTest {

    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotTreatmentRepository treatmentRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthSessionService authSessionService;

    private BookslotOnboardingService service;
    private User owner;
    private HttpServletRequest request;
    private AuthSessionContext context;

    @BeforeEach
    void setUp() {
        BookslotHostLabelService hostLabelService = new BookslotHostLabelService(workspaceRepository);
        service = new BookslotOnboardingService(
                workspaceRepository,
                treatmentRepository,
                hostLabelService,
                workspaceGuard,
                userRepository,
                authSessionService);
        owner = new User()
                .setLogin("owner1")
                .setRoles(new ArrayList<>(List.of("USER")))
                .setParameters(new HashMap<>());
        request = mock(HttpServletRequest.class);
        context = new AuthSessionContext().setDeviceId("device-1");
        lenient().when(workspaceGuard.requireCurrentUser()).thenReturn(owner);
    }

    @Test
    void create_bindsWorkspaceIdAndReturnsToken() {
        when(workspaceGuard.workspaceIdFromUser(owner)).thenReturn(null);
        when(workspaceRepository.existsByHostLabel("marianails")).thenReturn(false);
        when(workspaceRepository.save(any(BookslotWorkspace.class))).thenAnswer(invocation -> {
            BookslotWorkspace w = invocation.getArgument(0);
            if (w.getId() == null) {
                w.setId("ws_marianails");
            }
            return w;
        });
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(authSessionService.resolveContext(request)).thenReturn(context);
        when(authSessionService.createSession(any(User.class), eq(context)))
                .thenReturn(new AuthResponseDTO().setAccessToken("fresh-jwt"));

        OnboardingWorkspaceResponse response = service.create(
                new CreateOnboardingWorkspaceRequest().setHostLabel("MariaNails"), request);

        assertEquals("fresh-jwt", response.getAccessToken());
        assertEquals("marianails", response.getWorkspace().getHostLabel());
        assertEquals("ws_marianails", owner.getParameters().get("workspaceId"));
        assertTrue(owner.getRoles().contains("SALON_OWNER"));
        assertFalse(Boolean.TRUE.equals(response.getWorkspace().getPublished()));
    }

    @Test
    void create_secondCallReturnsExistingWorkspace() {
        owner.setParameters(new HashMap<>(Map.of("workspaceId", "ws_marianails")));
        when(workspaceGuard.workspaceIdFromUser(owner)).thenReturn("ws_marianails");
        BookslotWorkspace existing = new BookslotWorkspace()
                .setId("ws_marianails")
                .setHostLabel("marianails")
                .setPublished(false);
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(existing));
        when(authSessionService.resolveContext(request)).thenReturn(context);
        when(authSessionService.createSession(any(User.class), eq(context)))
                .thenReturn(new AuthResponseDTO().setAccessToken("same-user-jwt"));

        OnboardingWorkspaceResponse response = service.create(
                new CreateOnboardingWorkspaceRequest().setHostLabel("marianails"), request);

        assertEquals("ws_marianails", response.getWorkspace().getId());
        assertEquals("same-user-jwt", response.getAccessToken());
        verify(workspaceRepository, never()).save(any(BookslotWorkspace.class));
    }

    @Test
    void create_conflictWhenUserBoundToDifferentLabel() {
        when(workspaceGuard.workspaceIdFromUser(owner)).thenReturn("ws_marianails");
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws_marianails").setHostLabel("marianails")));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.create(new CreateOnboardingWorkspaceRequest().setHostLabel("oksananails"), request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("workspace_already_exists", ex.getReason());
    }

    @Test
    void create_conflictWhenHostLabelTaken() {
        when(workspaceGuard.workspaceIdFromUser(owner)).thenReturn(null);
        when(workspaceRepository.existsByHostLabel("oksananails")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.create(new CreateOnboardingWorkspaceRequest().setHostLabel("oksananails"), request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("host_label_taken", ex.getReason());
    }

    @Test
    void publish_requiresTreatments() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws_marianails").setHostLabel("marianails").setPublished(false)));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws_marianails")).thenReturn(List.of());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.publish("ws_marianails"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("treatments_required", ex.getReason());
        verify(workspaceGuard).assertCanAccessWorkspace("ws_marianails");
    }
}
