package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslationService;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslator;
import com.panasiuk.pidkati.service.bookslot.i18n.WorkspaceTranslateAllService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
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
    @Mock
    private WorkspaceTranslateAllService workspaceTranslateAllService;

    private BookslotAdminWorkspaceService service;

    @BeforeEach
    void setUp() {
        service = new BookslotAdminWorkspaceService(
                workspaceRepository,
                workspaceGuard,
                new OwnerCopyTranslationService(translator),
                workspaceTranslateAllService);
    }

    @Test
    void patch_savesSourceAndQueuesTranslation() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Velvet")))
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Запишіть сет"))));

        assertEquals("Velvet", result.getTitlesByLocale().get("uk"));
        assertNull(result.getTitlesByLocale().get("cs"));
        assertEquals("Запишіть сет", result.getTaglineByLocale().get("uk"));
        assertEquals(Boolean.TRUE, result.getTranslationQueued());
        verify(translator, never()).translate(anyString(), any(), anyList());
        verify(workspaceTranslateAllService).enqueueProfile("ws");
    }

    @Test
    void patch_savesWithoutPolicyWhenManualLocaleAndSourceTaglineChanged() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Old", "de", "Manuell")))
                .setManualLocalesByField(new LinkedHashMap<>(Map.of("tagline", List.of("de"))));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "New")))
                .setManualLocalesByField(new LinkedHashMap<>(Map.of("tagline", List.of("de")))));

        assertEquals("New", result.getTaglineByLocale().get("uk"));
        assertEquals("Manuell", result.getTaglineByLocale().get("de"));
        assertEquals(Boolean.TRUE, result.getTranslationQueued());
        verify(workspaceRepository).save(any());
        verify(translator, never()).translate(anyString(), anyString(), anyList());
        verify(workspaceTranslateAllService).enqueueProfile("ws");
    }

    @Test
    void patch_keepManualLeavesEditedLocale() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Old", "de", "Manuell")))
                .setManualLocalesByField(new LinkedHashMap<>(Map.of("tagline", List.of("de"))));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setRetranslatePolicy("KEEP_MANUAL")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "New"))));

        assertEquals("New", result.getTaglineByLocale().get("uk"));
        assertEquals("Manuell", result.getTaglineByLocale().get("de"));
        assertEquals(Boolean.TRUE, result.getTranslationQueued());
        verify(workspaceTranslateAllService).enqueueProfile("ws");
    }

    @Test
    void patch_forceTranslateCallsGeminiWhenSourceUnchanged() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Запишіть сет")));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setForceTranslate(true)
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Запишіть сет"))));

        assertEquals("Запишіть сет", result.getTaglineByLocale().get("uk"));
        assertEquals(Boolean.TRUE, result.getTranslationQueued());
        verify(translator, never()).translate(anyString(), any(), anyList());
        verify(workspaceTranslateAllService).enqueueProfile("ws");
    }

    @Test
    void patch_withoutSourceLocaleCopiesTitleAndSkipsGemini() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("en", "Velvet")))
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("en", "Hello"))));

        assertEquals("Velvet", result.getTitlesByLocale().get("en"));
        assertNull(result.getTitlesByLocale().get("cs"));
        assertEquals("Hello", result.getTaglineByLocale().get("en"));
        verify(translator, never()).translate(anyString(), anyString(), anyList());
    }

    @Test
    void patch_doesNotFailWhenTranslatorWouldFailOnSave() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "New"))));

        assertEquals("New", result.getTaglineByLocale().get("uk"));
        assertEquals(Boolean.TRUE, result.getTranslationQueued());
        verify(workspaceTranslateAllService).enqueueProfile("ws");
    }

    @Test
    void patch_persistsHeroCopyTogglesAndDefaultsMissingToOn() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto unset = service.patch("ws", new WorkspaceAdminDto());
        assertEquals(Boolean.TRUE, unset.getHeroKickerEnabled());
        assertEquals(Boolean.TRUE, unset.getHeroHintEnabled());

        WorkspaceAdminDto hidden = service.patch("ws", new WorkspaceAdminDto()
                .setHeroKickerEnabled(false)
                .setHeroHintEnabled(false));
        assertEquals(Boolean.FALSE, hidden.getHeroKickerEnabled());
        assertEquals(Boolean.FALSE, hidden.getHeroHintEnabled());
    }

    @Test
    void patch_persistsHeroCopyPercentsAndDefaultsMissing() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto unset = service.patch("ws", new WorkspaceAdminDto());
        assertEquals(8.0, unset.getHeroCopyX());
        assertEquals(82.0, unset.getHeroCopyY());

        WorkspaceAdminDto moved = service.patch("ws", new WorkspaceAdminDto()
                .setHeroCopyX(120.0)
                .setHeroCopyY(-2.0));
        assertEquals(100.0, moved.getHeroCopyX());
        assertEquals(0.0, moved.getHeroCopyY());
    }

    @Test
    void patch_remapsHeroSlideLayoutsWhenPathsReorder() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws")
                .setHeroAssetPaths(new java.util.ArrayList<>(java.util.List.of("a.jpg", "b.jpg")))
                .setHeroSlideLayouts(new java.util.ArrayList<>(java.util.List.of(
                        new com.panasiuk.pidkati.model.bookslot.HeroSlideLayout()
                                .setFit("cover").setFocusX(20.0).setFocusY(80.0),
                        new com.panasiuk.pidkati.model.bookslot.HeroSlideLayout()
                                .setFit("contain").setFocusX(50.0).setFocusY(50.0)
                )));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setHeroAssetPaths(java.util.List.of("b.jpg", "a.jpg")));
        assertEquals("contain", result.getHeroSlideLayouts().get(0).getFit());
        assertEquals("cover", result.getHeroSlideLayouts().get(1).getFit());
        assertEquals(20.0, result.getHeroSlideLayouts().get(1).getFocusX());
    }

    @Test
    void patch_persistsHeroTaglineEnabled() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto().setHeroTaglineEnabled(false));
        assertEquals(Boolean.FALSE, workspace.getHeroTaglineEnabled());
        assertFalse(workspace.heroTaglineIsEnabled());
        assertFalse(result.getHeroTaglineEnabled());
    }

    @Test
    void patch_trimsAndPersistsThreadsHandle() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WorkspaceAdminDto result = service.patch("ws", new WorkspaceAdminDto()
                .setThreadsHandle("  velvetnails  "));

        assertEquals("velvetnails", workspace.getThreadsHandle());
        assertEquals("velvetnails", result.getThreadsHandle());
        verify(workspaceRepository).save(any());
    }

    @Test
    void patch_doesNotClearThreadsHandleWhenPatchOmitsIt() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws")
                .setThreadsHandle("keep-me");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.patch("ws", new WorkspaceAdminDto().setCity("Praha"));

        assertEquals("keep-me", workspace.getThreadsHandle());
    }
}
