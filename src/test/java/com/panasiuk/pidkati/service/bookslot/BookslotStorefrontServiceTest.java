package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotPortfolioAssetRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceSettingsRepository;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotStorefrontServiceTest {

    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotTreatmentRepository treatmentRepository;
    @Mock
    private BookslotPortfolioAssetRepository portfolioRepository;
    @Mock
    private BookslotWorkspaceSettingsRepository settingsRepository;
    @Mock
    private BookslotBillingService billingService;
    @Mock
    private BookslotClaimService claimService;

    private BookslotStorefrontService service;

    @BeforeEach
    void setUp() {
        lenient().when(billingService.bookingsEnabled(any())).thenReturn(true);
        service = new BookslotStorefrontService(
                workspaceRepository,
                treatmentRepository,
                portfolioRepository,
                settingsRepository,
                billingService,
                claimService);
    }

    @Test
    void workspaceByHost_returnsDtoWhenPublished() {
        BookslotWorkspace w = new BookslotWorkspace()
                .setId("ws1")
                .setHostLabel("velvetnails")
                .setTitlesByLocale(Map.of("en", "Velvet Nails"))
                .setCity("Praha")
                .setCityByLocale(Map.of("cs", "Praha"))
                .setAddressLine("Fiktivní 1")
                .setPublished(true);
        when(workspaceRepository.findByHostLabelAndPublishedTrue("velvetnails")).thenReturn(Optional.of(w));

        var dto = service.workspaceByHost("velvetnails");
        assertEquals("velvetnails", dto.getHostLabel());
        assertEquals("Velvet Nails", dto.getTitlesByLocale().get("en"));
        assertEquals("Praha", dto.getCity());
        assertEquals("Praha", dto.getCityByLocale().get("cs"));
        assertEquals("Fiktivní 1", dto.getAddressLine());
        assertEquals(Boolean.FALSE, dto.getHeroKickerEnabled());
        assertEquals(Boolean.TRUE, dto.getHeroHintEnabled());
        assertEquals(Boolean.TRUE, dto.getBookingsEnabled());
    }

    @Test
    void workspaceByHost_setsBookingsEnabledFalseWhenBillingDisabled() {
        BookslotWorkspace w = new BookslotWorkspace()
                .setId("ws1")
                .setHostLabel("velvetnails")
                .setPublished(true);
        when(workspaceRepository.findByHostLabelAndPublishedTrue("velvetnails")).thenReturn(Optional.of(w));
        when(billingService.bookingsEnabled("ws1")).thenReturn(false);

        var dto = service.workspaceByHost("velvetnails");
        assertFalse(dto.getBookingsEnabled());
    }

    @Test
    void workspaceByHost_notFoundWhenMissing() {
        when(workspaceRepository.findByHostLabelAndPublishedTrue("missing")).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> service.workspaceByHost("missing"));
    }

    @Test
    void treatments_listsOnlyPublishedForWorkspace() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws1").setPublished(true)));
        when(treatmentRepository.findByWorkspaceIdAndPublishedTrueOrderBySortIndexAsc("ws1"))
                .thenReturn(List.of(new BookslotTreatment()
                        .setId("trt_pub")
                        .setWorkspaceId("ws1")
                        .setPublished(true)));

        var listed = service.treatments("ws1");
        assertEquals(1, listed.size());
        assertEquals("trt_pub", listed.get(0).getId());
        assertEquals("CZK", listed.get(0).getCurrency());
    }

    @Test
    void treatments_resolveWorkspaceDefaultAndServiceOverride() {
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws1").setPublished(true).setDefaultCurrency("UAH")));
        when(treatmentRepository.findByWorkspaceIdAndPublishedTrueOrderBySortIndexAsc("ws1"))
                .thenReturn(List.of(
                        new BookslotTreatment().setId("trt_inherit").setWorkspaceId("ws1").setPublished(true),
                        new BookslotTreatment().setId("trt_eur").setWorkspaceId("ws1").setPublished(true).setCurrency("EUR")));

        var listed = service.treatments("ws1");
        assertEquals("UAH", listed.get(0).getCurrency());
        assertEquals("EUR", listed.get(1).getCurrency());
    }

    @Test
    void treatments_notFoundWhenWorkspaceUnpublished() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws_marianails").setHostLabel("marianails").setPublished(false)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.treatments("ws_marianails"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("workspace_not_found", ex.getReason());
    }
}
