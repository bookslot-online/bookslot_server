package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateOnboardingWorkspaceRequest;
import com.panasiuk.pidkati.dto.bookslot.OnboardingWorkspaceResponse;
import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentsBatchDto;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslationService;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslator;
import com.panasiuk.pidkati.service.bookslot.i18n.WorkspaceTranslateAllService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotOnboardingServiceTest {

    private static final Instant ACCEPTED_AT = Instant.parse("2026-12-09T12:00:00Z");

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
    @Mock
    private OwnerCopyTranslator translator;
    @Mock
    private WorkspaceTranslateAllService workspaceTranslateAllService;
    @Mock
    private BookslotBillingService billingService;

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
                authSessionService,
                new OwnerCopyTranslationService(translator),
                workspaceTranslateAllService,
                billingService);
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
        when(authSessionService.createSession(any(User.class), eq(context), any(), any()))
                .thenReturn(new AuthResponseDTO().setAccessToken(null));

        OnboardingWorkspaceResponse response = service.create(
                new CreateOnboardingWorkspaceRequest().setHostLabel("MariaNails"), request);

        assertNull(response.getAccessToken());
        assertEquals("marianails", response.getWorkspace().getHostLabel());
        assertEquals("ws_marianails", owner.getParameters().get("workspaceId"));
        assertTrue(owner.getRoles().contains("SALON_OWNER"));
        assertFalse(Boolean.TRUE.equals(response.getWorkspace().getPublished()));
        assertEquals("CZK", response.getWorkspace().getDefaultCurrency());
        ArgumentCaptor<BookslotWorkspace> saved = ArgumentCaptor.forClass(BookslotWorkspace.class);
        verify(workspaceRepository).save(saved.capture());
        assertEquals("owner1", saved.getValue().getOwnerUserId());
        assertEquals(Boolean.FALSE, saved.getValue().getHeroTaglineEnabled());
        assertFalse(saved.getValue().heroTaglineIsEnabled());
    }

    @Test
    void create_storesRequestedDefaultCurrency() {
        when(workspaceGuard.workspaceIdFromUser(owner)).thenReturn(null);
        when(workspaceRepository.existsByHostLabel("marianails")).thenReturn(false);
        when(workspaceRepository.save(any(BookslotWorkspace.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(authSessionService.resolveContext(request)).thenReturn(context);
        when(authSessionService.createSession(any(User.class), eq(context), any(), any()))
                .thenReturn(new AuthResponseDTO().setAccessToken(null));

        OnboardingWorkspaceResponse response = service.create(
                new CreateOnboardingWorkspaceRequest().setHostLabel("MariaNails").setDefaultCurrency("uah"),
                request);

        assertEquals("UAH", response.getWorkspace().getDefaultCurrency());
        ArgumentCaptor<BookslotWorkspace> cap = ArgumentCaptor.forClass(BookslotWorkspace.class);
        verify(workspaceRepository).save(cap.capture());
        assertEquals("UAH", cap.getValue().getDefaultCurrency());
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
        when(authSessionService.createSession(any(User.class), eq(context), any(), any()))
                .thenReturn(new AuthResponseDTO().setAccessToken(null));

        OnboardingWorkspaceResponse response = service.create(
                new CreateOnboardingWorkspaceRequest().setHostLabel("marianails"), request);

        assertEquals("ws_marianails", response.getWorkspace().getId());
        assertNull(response.getAccessToken());
        verify(workspaceRepository, never()).save(any(BookslotWorkspace.class));
    }

    @Test
    void create_conflictWhenUserBoundToDifferentLabel() {
        when(workspaceGuard.workspaceIdFromUser(owner)).thenReturn("ws_marianails");
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws_marianails").setHostLabel("marianails")));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.create(new CreateOnboardingWorkspaceRequest().setHostLabel("velvetnails"), request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("workspace_already_exists", ex.getReason());
    }

    @Test
    void create_conflictWhenHostLabelTaken() {
        when(workspaceGuard.workspaceIdFromUser(owner)).thenReturn(null);
        when(workspaceRepository.existsByHostLabel("velvetnails")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.create(new CreateOnboardingWorkspaceRequest().setHostLabel("velvetnails"), request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("host_label_taken", ex.getReason());
    }

    @Test
    void create_conflictWhenSaveHitsDuplicateHostLabel() {
        when(workspaceGuard.workspaceIdFromUser(owner)).thenReturn(null);
        when(workspaceRepository.existsByHostLabel("marianails")).thenReturn(false);
        when(workspaceRepository.save(any(BookslotWorkspace.class)))
                .thenThrow(new DuplicateKeyException("E11000 duplicate key hostLabel"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.create(new CreateOnboardingWorkspaceRequest().setHostLabel("marianails"), request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("host_label_taken", ex.getReason());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void replaceTreatments_rejectsDurationZeroOrTenAsPricingInvalid() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws_marianails").setHostLabel("marianails")));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws_marianails")).thenReturn(List.of());

        for (int duration : List.of(0, 10)) {
            TreatmentsBatchDto batch = new TreatmentsBatchDto().setTreatments(List.of(
                    new TreatmentAdminDto()
                            .setTitlesByLocale(Map.of("en", "Gel"))
                            .setPriceMinorUnits(65000)
                            .setDurationMinutes(duration)));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                    service.replaceTreatments("ws_marianails", batch));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode(), "duration " + duration);
            assertEquals("pricing_invalid", ex.getReason(), "duration " + duration);
        }

        verify(treatmentRepository, never()).save(any(BookslotTreatment.class));
    }

    @Test
    void replaceTreatments_doesNotReuseForeignTreatmentId() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws_marianails").setHostLabel("marianails")));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws_marianails")).thenReturn(List.of(
                new BookslotTreatment().setId("trt_owned").setWorkspaceId("ws_marianails")));
        when(treatmentRepository.save(any(BookslotTreatment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TreatmentsBatchDto batch = new TreatmentsBatchDto().setTreatments(List.of(
                new TreatmentAdminDto()
                        .setId("trt_foreign")
                        .setWorkspaceId("ws_other")
                        .setTitlesByLocale(Map.of("en", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(45)
                        .setPublished(false)));

        List<TreatmentAdminDto> saved = service.replaceTreatments("ws_marianails", batch);

        ArgumentCaptor<BookslotTreatment> captor = ArgumentCaptor.forClass(BookslotTreatment.class);
        verify(treatmentRepository).save(captor.capture());
        BookslotTreatment persisted = captor.getValue();
        assertNotEquals("trt_foreign", persisted.getId());
        assertNotEquals("trt_foreign", saved.get(0).getId());
        assertEquals("ws_marianails", persisted.getWorkspaceId());
        assertFalse(persisted.isPublished());
        assertFalse(saved.get(0).isPublished());
        verify(treatmentRepository).deleteByWorkspaceId("ws_marianails");
        verify(workspaceTranslateAllService, never()).enqueueTreatments(any(), any());
    }

    @Test
    void replaceTreatments_queuesBackgroundTranslationForSourceCopy() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws_marianails").setHostLabel("marianails")));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws_marianails")).thenReturn(List.of());
        when(treatmentRepository.save(any(BookslotTreatment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TreatmentsBatchDto batch = new TreatmentsBatchDto()
                .setSourceLocale("uk")
                .setTreatments(List.of(
                        new TreatmentAdminDto()
                                .setTitlesByLocale(Map.of("uk", "Манікюр"))
                                .setPriceMinorUnits(45000)
                                .setDurationMinutes(45)));

        List<TreatmentAdminDto> saved = service.replaceTreatments("ws_marianails", batch);

        assertEquals("Манікюр", saved.get(0).getTitlesByLocale().get("uk"));
        ArgumentCaptor<List<String>> ids = ArgumentCaptor.forClass(List.class);
        verify(workspaceTranslateAllService).enqueueTreatments(eq("ws_marianails"), ids.capture());
        assertEquals(1, ids.getValue().size());
        verify(translator, never()).translate(anyString(), any(), anyList());
    }

    @Test
    void replaceTreatments_persistsUnpublished() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws_marianails").setHostLabel("marianails").setPublished(false)));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws_marianails")).thenReturn(List.of());
        when(treatmentRepository.save(any(BookslotTreatment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TreatmentsBatchDto batch = new TreatmentsBatchDto().setTreatments(List.of(
                new TreatmentAdminDto()
                        .setTitlesByLocale(Map.of("en", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(45)
                        .setPublished(true)));

        List<TreatmentAdminDto> saved = service.replaceTreatments("ws_marianails", batch);

        ArgumentCaptor<BookslotTreatment> captor = ArgumentCaptor.forClass(BookslotTreatment.class);
        verify(treatmentRepository).save(captor.capture());
        assertFalse(captor.getValue().isPublished());
        assertFalse(saved.get(0).isPublished());
    }

    @Test
    void publish_setsTreatmentsPublished() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws_marianails")
                .setHostLabel("marianails")
                .setPublished(false);
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));
        BookslotTreatment treatment = new BookslotTreatment()
                .setId("trt_1")
                .setWorkspaceId("ws_marianails")
                .setTitlesByLocale(Map.of("en", "Gel"))
                .setPriceMinorUnits(65000)
                .setPublished(false);
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws_marianails")).thenReturn(List.of(treatment));
        when(workspaceRepository.save(any(BookslotWorkspace.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(treatmentRepository.save(any(BookslotTreatment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.publish("ws_marianails", ACCEPTED_AT);

        assertTrue(response.isPublished());
        assertTrue(workspace.isPublished());
        assertEquals(ACCEPTED_AT, workspace.getContentResponsibilityAcceptedAt());
        ArgumentCaptor<BookslotTreatment> captor = ArgumentCaptor.forClass(BookslotTreatment.class);
        verify(treatmentRepository).save(captor.capture());
        assertTrue(captor.getValue().isPublished());
        verify(billingService).startTrialIfAbsent(workspace);
    }

    @Test
    void publish_withoutResponsibility_returns400() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws_marianails")
                .setHostLabel("marianails")
                .setPublished(false);
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(workspace));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.publish("ws_marianails", null));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("content_responsibility_required", ex.getReason());
        assertFalse(workspace.isPublished());
        verify(workspaceRepository, never()).save(any(BookslotWorkspace.class));
        verify(treatmentRepository, never()).save(any(BookslotTreatment.class));
        verify(billingService, never()).startTrialIfAbsent(any());
    }

    @Test
    void replaceTreatments_conflictWhenWorkspaceAlreadyPublished() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setHostLabel("marianails")
                        .setPublished(true)));

        TreatmentsBatchDto batch = new TreatmentsBatchDto().setTreatments(List.of(
                new TreatmentAdminDto()
                        .setTitlesByLocale(Map.of("en", "Gel"))
                        .setPriceMinorUnits(65000)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.replaceTreatments("ws_marianails", batch));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("already_published", ex.getReason());
        verify(treatmentRepository, never()).deleteByWorkspaceId("ws_marianails");
        verify(treatmentRepository, never()).save(any(BookslotTreatment.class));
    }

    @Test
    void publish_conflictWhenWorkspaceAlreadyPublished() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setHostLabel("marianails")
                        .setPublished(true)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.publish("ws_marianails", ACCEPTED_AT));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("already_published", ex.getReason());
        verify(workspaceRepository, never()).save(any(BookslotWorkspace.class));
        verify(treatmentRepository, never()).save(any(BookslotTreatment.class));
        verify(billingService, never()).startTrialIfAbsent(any());
    }

    @Test
    void publish_requiresTreatments() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws_marianails").setHostLabel("marianails").setPublished(false)));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws_marianails")).thenReturn(List.of());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.publish("ws_marianails", ACCEPTED_AT));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("treatments_required", ex.getReason());
        verify(workspaceGuard).assertCanAccessWorkspace("ws_marianails");
        verify(billingService, never()).startTrialIfAbsent(any());
    }
}
