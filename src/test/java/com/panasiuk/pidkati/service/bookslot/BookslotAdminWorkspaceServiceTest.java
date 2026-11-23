package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.exception.TranslationFailedException;
import com.panasiuk.pidkati.exception.TranslationPolicyRequiredException;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.i18n.AppLocales;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslationService;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslator;
import com.panasiuk.pidkati.service.bookslot.i18n.TranslationField;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotAdminWorkspaceServiceTest {

    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private OwnerCopyTranslator translator;

    private BookslotAdminWorkspaceService service;

    @BeforeEach
    void setUp() {
        service = new BookslotAdminWorkspaceService(
                workspaceRepository,
                workspaceGuard,
                new OwnerCopyTranslationService(translator));
    }

    @Test
    void patch_translatesTaglineAndBroadcastsTitleToEveryLocale() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(translator.translate(eq("uk"), eq("Velvet"), anyList()))
                .thenReturn(Map.of("tagline", Map.of("en", "Book your set")));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Velvet")))
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Запишіть сет"))));

        for (String locale : AppLocales.ALL) {
            assertEquals("Velvet", result.getTitlesByLocale().get(locale));
        }
        assertEquals("Запишіть сет", result.getTaglineByLocale().get("uk"));
        assertEquals("Book your set", result.getTaglineByLocale().get("en"));

        ArgumentCaptor<List<TranslationField>> fields = ArgumentCaptor.forClass(List.class);
        verify(translator).translate(eq("uk"), eq("Velvet"), fields.capture());
        assertEquals(1, fields.getValue().size());
        assertEquals("tagline", fields.getValue().get(0).id());
    }

    @Test
    void patch_requiresPolicyWhenManualLocaleAndSourceTaglineChanged() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Old", "de", "Manuell")))
                .setManualLocalesByField(new LinkedHashMap<>(Map.of("tagline", List.of("de"))));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));

        assertThrows(TranslationPolicyRequiredException.class, () ->
                service.patch("ws", new WorkspaceAdminDto()
                        .setSourceLocale("uk")
                        .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "New")))
                        .setManualLocalesByField(new LinkedHashMap<>(Map.of("tagline", List.of("de"))))));

        verify(translator, never()).translate(anyString(), anyString(), anyList());
    }

    @Test
    void patch_keepManualLeavesEditedLocale() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Old", "de", "Manuell")))
                .setManualLocalesByField(new LinkedHashMap<>(Map.of("tagline", List.of("de"))));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(translator.translate(eq("uk"), any(), anyList()))
                .thenReturn(Map.of("tagline", Map.of("en", "Book your set", "de", "Bitte buchen")));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setRetranslatePolicy("KEEP_MANUAL")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "New"))));

        assertEquals("New", result.getTaglineByLocale().get("uk"));
        assertEquals("Book your set", result.getTaglineByLocale().get("en"));
        assertEquals("Manuell", result.getTaglineByLocale().get("de"));
    }

    @Test
    void patch_forceTranslateCallsGeminiWhenSourceUnchanged() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Запишіть сет")));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(translator.translate(eq("uk"), any(), anyList()))
                .thenReturn(Map.of("tagline", Map.of("en", "Book your set")));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setForceTranslate(true)
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Запишіть сет"))));

        assertEquals("Book your set", result.getTaglineByLocale().get("en"));
        verify(translator).translate(eq("uk"), any(), anyList());
    }

    @Test
    void patch_withoutSourceLocaleBroadcastsTitleAndSkipsGemini() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("en", "Velvet")))
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("en", "Hello"))));

        for (String locale : AppLocales.ALL) {
            assertEquals("Velvet", result.getTitlesByLocale().get(locale));
        }
        assertEquals("Hello", result.getTaglineByLocale().get("en"));
        verify(translator, never()).translate(anyString(), anyString(), anyList());
    }

    @Test
    void patch_wrapsTranslatorFailure() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(translator.translate(anyString(), any(), anyList()))
                .thenThrow(new IllegalStateException("TRANSLATION_FAILED: HTTP 429"));

        TranslationFailedException ex = assertThrows(TranslationFailedException.class, () ->
                service.patch("ws", new WorkspaceAdminDto()
                        .setSourceLocale("uk")
                        .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "New")))));
        assertEquals("TRANSLATION_FAILED", ex.getErrorCode());
    }
}
