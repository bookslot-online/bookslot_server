package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotPortfolioAssetRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceSettingsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    @InjectMocks
    private BookslotStorefrontService service;

    @Test
    void workspaceByHost_returnsDtoWhenPublished() {
        BookslotWorkspace w = new BookslotWorkspace()
                .setId("ws1")
                .setHostLabel("oksananails")
                .setTitlesByLocale(Map.of("en", "Oksana"))
                .setPublished(true);
        when(workspaceRepository.findByHostLabelAndPublishedTrue("oksananails")).thenReturn(Optional.of(w));

        var dto = service.workspaceByHost("oksananails");
        assertEquals("oksananails", dto.getHostLabel());
        assertEquals("Oksana", dto.getTitlesByLocale().get("en"));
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
