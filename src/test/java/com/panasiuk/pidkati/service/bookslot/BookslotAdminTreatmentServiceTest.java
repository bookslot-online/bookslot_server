package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentCategoryRewriteDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPricingMode;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.i18n.AppLocales;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslationService;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslator;
import com.panasiuk.pidkati.service.bookslot.i18n.WorkspaceTranslateAllService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotAdminTreatmentServiceTest {

    @Mock
    private BookslotTreatmentRepository treatmentRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private BookslotPortfolioUploadService uploadService;
    @Mock
    private OwnerCopyTranslator translator;
    @Mock
    private WorkspaceTranslateAllService workspaceTranslateAllService;
    @Mock
    private BookslotSecurityAuditService auditService;

    private BookslotAdminTreatmentService service;

    @BeforeEach
    void setUp() {
        service = new BookslotAdminTreatmentService(
                treatmentRepository,
                workspaceRepository,
                workspaceGuard,
                uploadService,
                new OwnerCopyTranslationService(translator),
                workspaceTranslateAllService,
                auditService);
    }

    @Test
    void create_withoutSourceLocaleDoesNotCallGemini() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(new BookslotWorkspace().setId("ws")));
        when(treatmentRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> inv.getArgument(0));

        TreatmentAdminDto saved = service.create(new TreatmentAdminDto()
                .setWorkspaceId("ws")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Манікюр", "en", "Manicure")))
                .setPriceMinorUnits(45000)
                .setDurationMinutes(45));

        assertEquals("Манікюр", saved.getTitlesByLocale().get("uk"));
        assertEquals("Manicure", saved.getTitlesByLocale().get("en"));
        verify(translator, never()).translate(anyString(), anyString(), anyList());
        verify(workspaceTranslateAllService, never()).enqueueTreatments(anyString(), anyList());
    }

    @Test
    void create_hourlyPersistsPricingAndMirrors() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(new BookslotWorkspace().setId("ws")));
        when(treatmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TreatmentAdminDto saved = service.create(new TreatmentAdminDto()
                .setWorkspaceId("ws")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Photo")))
                .setPricing(new BookslotTreatmentPricing()
                        .setMode(BookslotPricingMode.HOURLY)
                        .setAmountMinorUnits(150000)
                        .setMinDurationMinutes(60)
                        .setMaxDurationMinutes(240)));

        assertEquals(BookslotPricingMode.HOURLY, saved.getPricing().getMode());
        assertEquals(150000L, saved.getPriceMinorUnits());
        assertEquals(60, saved.getDurationMinutes());
        ArgumentCaptor<BookslotTreatment> cap = ArgumentCaptor.forClass(BookslotTreatment.class);
        verify(treatmentRepository).save(cap.capture());
        assertEquals(60, cap.getValue().getPricing().getMinDurationMinutes());
    }

    @Test
    void create_rejectsHourlyWithBadRange() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(new BookslotWorkspace().setId("ws")));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.create(new TreatmentAdminDto()
                        .setWorkspaceId("ws")
                        .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Photo")))
                        .setPricing(new BookslotTreatmentPricing()
                                .setMode(BookslotPricingMode.HOURLY)
                                .setAmountMinorUnits(150000)
                                .setMinDurationMinutes(45)
                                .setMaxDurationMinutes(120))));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("pricing_invalid", ex.getReason());
        verify(treatmentRepository, never()).save(any());
    }

    @Test
    void create_rootPriceAndDurationPersistsNestedFixedPricing() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(new BookslotWorkspace().setId("ws")));
        when(treatmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TreatmentAdminDto saved = service.create(new TreatmentAdminDto()
                .setWorkspaceId("ws")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Photo")))
                .setPriceMinorUnits(45000)
                .setDurationMinutes(45));

        assertEquals(BookslotPricingMode.FIXED, saved.getPricing().getMode());
        assertEquals(45000L, saved.getPriceMinorUnits());
        assertEquals(45, saved.getDurationMinutes());
        ArgumentCaptor<BookslotTreatment> cap = ArgumentCaptor.forClass(BookslotTreatment.class);
        verify(treatmentRepository).save(cap.capture());
        assertEquals(BookslotPricingMode.FIXED, cap.getValue().getPricing().getMode());
        assertEquals(45000L, cap.getValue().getPricing().getAmountMinorUnits());
        assertEquals(45, cap.getValue().getPricing().getDurationMinutes());
        assertEquals(45000L, cap.getValue().getPriceMinorUnits());
        assertEquals(45, cap.getValue().getDurationMinutes());
    }

    @Test
    void create_withSourceLocalePersistsThenQueuesTranslation() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(new BookslotWorkspace().setId("ws")));
        when(treatmentRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> inv.getArgument(0));

        TreatmentAdminDto saved = service.create(new TreatmentAdminDto()
                .setWorkspaceId("ws")
                .setSourceLocale("uk")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Family photo session")))
                .setDescriptionsByLocale(new LinkedHashMap<>(Map.of("uk", "Тепла сімейна фотосесія")))
                .setCategoriesByLocale(new LinkedHashMap<>(Map.of("uk", "Фотосесія")))
                .setPriceMinorUnits(45000)
                .setDurationMinutes(45));

        assertEquals("Family photo session", saved.getTitlesByLocale().get("uk"));
        assertEquals("Фотосесія", saved.getCategoriesByLocale().get("uk"));
        assertEquals(true, saved.getTranslationQueued());
        verify(translator, never()).translate(anyString(), anyString(), anyList());
        verify(workspaceTranslateAllService).enqueueTreatments(eq("ws"), anyList());
    }

    @Test
    void replace_savesWithoutPolicyWhenManualTitleChanged() {
        BookslotTreatment existing = new BookslotTreatment()
                .setId("1")
                .setWorkspaceId("ws")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Old", "de", "Manuell")))
                .setManualLocalesByField(new LinkedHashMap<>(Map.of("title", List.of("de"))));
        when(treatmentRepository.findById("1")).thenReturn(Optional.of(existing));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(new BookslotWorkspace().setId("ws")));
        when(treatmentRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> inv.getArgument(0));

        TreatmentAdminDto saved = service.replace("1", new TreatmentAdminDto()
                .setId("1")
                .setWorkspaceId("ws")
                .setSourceLocale("uk")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "New")))
                .setManualLocalesByField(new LinkedHashMap<>(Map.of("title", List.of("de"))))
                .setPriceMinorUnits(45000)
                .setDurationMinutes(45));

        assertEquals("New", saved.getTitlesByLocale().get("uk"));
        assertEquals("Manuell", saved.getTitlesByLocale().get("de"));
        assertEquals(Boolean.TRUE, saved.getTranslationQueued());
        verify(treatmentRepository).save(org.mockito.ArgumentMatchers.any());
        verify(translator, never()).translate(anyString(), anyString(), anyList());
        verify(workspaceTranslateAllService).enqueueTreatments(eq("ws"), anyList());
    }

    @Test
    void replace_persistsResultAssetLayouts() {
        BookslotTreatment existing = new BookslotTreatment()
                .setId("1")
                .setWorkspaceId("ws")
                .setResultAssetPaths(new java.util.ArrayList<>(List.of("/a.jpg", "/b.jpg")))
                .setResultAssetLayouts(new java.util.ArrayList<>(List.of(
                        new HeroSlideLayout().setFit("cover").setFocusX(50.0).setFocusY(50.0),
                        new HeroSlideLayout().setFit("cover").setFocusX(50.0).setFocusY(50.0))));
        when(treatmentRepository.findById("1")).thenReturn(Optional.of(existing));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(new BookslotWorkspace().setId("ws")));
        when(treatmentRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> inv.getArgument(0));

        TreatmentAdminDto saved = service.replace("1", new TreatmentAdminDto()
                .setId("1")
                .setWorkspaceId("ws")
                .setResultAssetPaths(List.of("/a.jpg", "/b.jpg"))
                .setResultAssetLayouts(List.of(
                        new HeroSlideLayout().setFit("cover").setFocusX(12.0).setFocusY(88.0),
                        new HeroSlideLayout().setFit("cover").setFocusX(50.0).setFocusY(50.0)))
                .setPriceMinorUnits(45000)
                .setDurationMinutes(45));

        assertEquals(12.0, saved.getResultAssetLayouts().get(0).getFocusX());
        assertEquals(88.0, saved.getResultAssetLayouts().get(0).getFocusY());
        ArgumentCaptor<BookslotTreatment> captor = ArgumentCaptor.forClass(BookslotTreatment.class);
        verify(treatmentRepository).save(captor.capture());
        assertEquals(12.0, captor.getValue().getResultAssetLayouts().get(0).getFocusX());
    }

    @Test
    void delete_skipsRepositoryWhenWorkspaceForbidden() {
        BookslotTreatment existing = new BookslotTreatment().setId("t1").setWorkspaceId("ws_other");
        when(treatmentRepository.findById("t1")).thenReturn(Optional.of(existing));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "workspace_forbidden"))
                .when(workspaceGuard).assertCanAccessWorkspace("ws_other");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.delete("t1"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(treatmentRepository, never()).deleteById("t1");
    }

    @Test
    void treatmentDelete_storesSnapshotBeforeRemovingRow() {
        BookslotTreatment existing = new BookslotTreatment()
                .setId("t1")
                .setWorkspaceId("ws_a")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("en", "Manicure")));
        when(treatmentRepository.findById("t1")).thenReturn(Optional.of(existing));
        when(workspaceGuard.requireCurrentUser()).thenReturn(new User().setLogin("maria"));

        service.delete("t1");

        ArgumentCaptor<String> snapshot = ArgumentCaptor.forClass(String.class);
        verify(auditService).recordDelete(
                eq("maria"),
                eq("unknown"),
                eq("DELETE_TREATMENT"),
                eq("treatment"),
                eq("t1"),
                eq("ws_a"),
                snapshot.capture());
        assertTrue(snapshot.getValue().contains("t1"));
        assertTrue(snapshot.getValue().contains("ws_a"));
        verify(treatmentRepository).deleteById("t1");
    }

    @Test
    void delete_skipsRepositoryWhenRateLimited() {
        BookslotTreatment existing = new BookslotTreatment().setId("t1").setWorkspaceId("ws");
        when(treatmentRepository.findById("t1")).thenReturn(Optional.of(existing));
        when(workspaceGuard.requireCurrentUser()).thenReturn(new User().setLogin("maria"));
        doThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "rate_limited"))
                .when(auditService)
                .recordDelete(eq("maria"), eq("unknown"), eq("DELETE_TREATMENT"), eq("treatment"),
                        eq("t1"), eq("ws"), any());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.delete("t1"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        verify(treatmentRepository, never()).deleteById("t1");
    }

    @Test
    void rewriteCategory_renamesMatchingTreatments() {
        BookslotTreatment hands = treatment("1", Map.of("uk", "Манікюр", "en", "Манікюр"));
        BookslotTreatment other = treatment("2", Map.of("en", "Pedicure"));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws"))
                .thenReturn(List.of(hands, other));

        service.rewriteCategory(new TreatmentCategoryRewriteDto()
                .setWorkspaceId("ws")
                .setFrom("манікюр")
                .setTo("Hands"));

        ArgumentCaptor<List<BookslotTreatment>> captor = ArgumentCaptor.forClass(List.class);
        verify(treatmentRepository).saveAll(captor.capture());
        assertEquals(1, captor.getValue().size());
        assertEquals("Hands", captor.getValue().get(0).getCategoriesByLocale().get("uk"));
        assertEquals("Hands", captor.getValue().get(0).getCategoriesByLocale().get("en"));
        assertEquals("Pedicure", other.getCategoriesByLocale().get("en"));
    }

    @Test
    void rewriteCategory_blankToUngroups() {
        BookslotTreatment hands = treatment("1", Map.of("en", "Hands"));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws"))
                .thenReturn(List.of(hands));

        service.rewriteCategory(new TreatmentCategoryRewriteDto()
                .setWorkspaceId("ws")
                .setFrom("Hands")
                .setTo(""));

        assertTrue(hands.getCategoriesByLocale().isEmpty());
        verify(treatmentRepository).saveAll(List.of(hands));
    }

    @Test
    void rewriteCategory_sameNameSkipsSave() {
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws")).thenReturn(List.of());
        service.rewriteCategory(new TreatmentCategoryRewriteDto()
                .setWorkspaceId("ws")
                .setFrom("Hands")
                .setTo("hands"));
        verify(treatmentRepository, never()).saveAll(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rewriteCategory_requiresFrom() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.rewriteCategory(new TreatmentCategoryRewriteDto().setWorkspaceId("ws").setFrom("  ")));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void rewriteCategory_withSourceLocaleCallsApplyCategoryRenameOnce() {
        OwnerCopyTranslationService translationService = mock(OwnerCopyTranslationService.class);
        BookslotAdminTreatmentService rewriting = new BookslotAdminTreatmentService(
                treatmentRepository,
                workspaceRepository,
                workspaceGuard,
                uploadService,
                translationService,
                workspaceTranslateAllService,
                auditService);
        BookslotTreatment hands = treatment("1", Map.of("uk", "Манікюр", "en", "Манікюр"));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws"))
                .thenReturn(List.of(hands));
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));

        TreatmentCategoryRewriteDto dto = new TreatmentCategoryRewriteDto()
                .setWorkspaceId("ws")
                .setFrom("манікюр")
                .setTo("Hands")
                .setSourceLocale("uk");
        when(translationService.persistCategoryRenameSource(List.of(hands), "Hands", dto, workspace))
                .thenReturn(new OwnerCopyTranslationService.CopyPersistResult(true, false));
        rewriting.rewriteCategory(dto);

        verify(translationService, times(1)).persistCategoryRenameSource(List.of(hands), "Hands", dto, workspace);
        verify(workspaceTranslateAllService).enqueueTreatments(eq("ws"), anyList());
        verify(translator, never()).translate(anyString(), anyString(), anyList());
    }

    @Test
    void writeCategory_emptyMapBroadcastsAllAppLocales() {
        BookslotTreatment treatment = new BookslotTreatment().setCategoriesByLocale(new LinkedHashMap<>());
        BookslotAdminTreatmentService.writeCategory(treatment, "Hands");
        assertEquals(AppLocales.ALL.size(), treatment.getCategoriesByLocale().size());
        for (String locale : AppLocales.ALL) {
            assertEquals("Hands", treatment.getCategoriesByLocale().get(locale));
        }
    }

    private static BookslotTreatment treatment(String id, Map<String, String> category) {
        return new BookslotTreatment()
                .setId(id)
                .setWorkspaceId("ws")
                .setCategoriesByLocale(new LinkedHashMap<>(category));
    }
}
