package com.panasiuk.pidkati.service.bookslot.i18n;

import com.panasiuk.pidkati.dto.bookslot.TranslationJobDto;
import com.panasiuk.pidkati.model.bookslot.BookslotTranslationJob;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotTranslationJobRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskExecutor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import com.panasiuk.pidkati.dto.bookslot.TranslationRunRequest;
import com.panasiuk.pidkati.exception.TranslationPolicyRequiredException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkspaceTranslateAllServiceTest {

    @Mock
    private BookslotTranslationJobRepository jobRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotTreatmentRepository treatmentRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private OwnerCopyTranslator translator;

    private WorkspaceTranslateAllService service;
    private final List<BookslotTranslationJob> savedJobs = new ArrayList<>();
    private final AtomicReference<BookslotTranslationJob> stored = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        savedJobs.clear();
        stored.set(null);
        service = new WorkspaceTranslateAllService(
                jobRepository,
                workspaceRepository,
                treatmentRepository,
                workspaceGuard,
                new OwnerCopyTranslationService(translator),
                Runnable::run);
    }

    @Test
    void run_returnsRunningImmediatelyAndFinishesInBackground() {
        BookslotWorkspace workspace = workspaceWithTagline("ws");
        BookslotTreatment treatment = new BookslotTreatment()
                .setId("t1")
                .setWorkspaceId("ws")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Манікюр")));
        when(jobRepository.save(any())).thenAnswer(inv -> {
            BookslotTranslationJob job = inv.getArgument(0);
            stored.set(copyJob(job));
            savedJobs.add(copyJob(job));
            return job;
        });
        when(jobRepository.findById("ws")).thenAnswer(inv -> Optional.ofNullable(stored.get()));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws")).thenReturn(List.of(treatment));
        when(treatmentRepository.findById("t1")).thenReturn(Optional.of(treatment));
        when(treatmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(translator.translate(anyString(), any(), anyList()))
                .thenReturn(Map.of("tagline", Map.of("en", "Book your set")));

        TranslationJobDto result = service.run("ws");

        verify(workspaceGuard).assertCanAccessWorkspace("ws");
        assertEquals("RUNNING", result.getStatus());
        assertEquals(2, result.getTotal());
        assertEquals(0, result.getDone());
        assertEquals("profile", result.getCurrentKind());
        assertEquals("RUNNING", savedJobs.get(0).getStatus());
        assertEquals("DONE", savedJobs.get(savedJobs.size() - 1).getStatus());
        assertEquals(2, savedJobs.get(savedJobs.size() - 1).getDone());
        verify(translator, atLeastOnce()).translate(anyString(), any(), anyList());
    }

    @Test
    void run_whileRunningAppendsMissingUnitsWithoutSecondProcess() {
        BookslotTranslationJob running = new BookslotTranslationJob()
                .setId("ws")
                .setStatus("RUNNING")
                .setDone(1)
                .setTotal(1)
                .setPendingUnits(new ArrayList<>(List.of("profile")))
                .setCurrentKind("service")
                .setCurrentLabel("Манікюр");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspaceWithTagline("ws")));
        when(jobRepository.findById("ws")).thenReturn(Optional.of(running));
        when(jobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws")).thenReturn(List.of(
                new BookslotTreatment().setId("t1")));

        TranslationJobDto result = service.run("ws");

        verify(workspaceGuard).assertCanAccessWorkspace("ws");
        assertEquals("RUNNING", result.getStatus());
        assertEquals(1, result.getDone());
        assertEquals(2, result.getTotal());
        verify(translator, never()).translate(anyString(), anyString(), anyList());
    }

    @Test
    void enqueueTreatments_startsJobForOneService() {
        BookslotWorkspace workspace = workspaceWithTagline("ws");
        BookslotTreatment treatment = new BookslotTreatment()
                .setId("t1")
                .setWorkspaceId("ws")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Манікюр")));
        when(jobRepository.save(any())).thenAnswer(inv -> {
            BookslotTranslationJob job = inv.getArgument(0);
            stored.set(copyJob(job));
            savedJobs.add(copyJob(job));
            return job;
        });
        when(jobRepository.findById("ws")).thenAnswer(inv -> Optional.ofNullable(stored.get()));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(treatmentRepository.findById("t1")).thenReturn(Optional.of(treatment));
        when(treatmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(translator.translate(anyString(), any(), anyList()))
                .thenReturn(Map.of("title", Map.of("en", "Manicure")));

        TranslationJobDto result = service.enqueueTreatments("ws", List.of("t1"));

        assertEquals("RUNNING", result.getStatus());
        assertEquals(1, result.getTotal());
        assertEquals("DONE", savedJobs.get(savedJobs.size() - 1).getStatus());
        verify(translator, atLeastOnce()).translate(anyString(), any(), anyList());
    }

    @Test
    void enqueueTreatments_doesNotWipePhotosAddedWhileTranslating() {
        BookslotWorkspace workspace = workspaceWithTagline("ws");
        BookslotTreatment beforePhotos = new BookslotTreatment()
                .setId("t1")
                .setWorkspaceId("ws")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Манікюр")));
        BookslotTreatment withPhotos = new BookslotTreatment()
                .setId("t1")
                .setWorkspaceId("ws")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Манікюр")))
                .setCoverAssetPath("/api/photo.jpg")
                .setResultAssetPaths(new ArrayList<>(List.of("/api/photo.jpg")));
        when(jobRepository.save(any())).thenAnswer(inv -> {
            BookslotTranslationJob job = inv.getArgument(0);
            stored.set(copyJob(job));
            savedJobs.add(copyJob(job));
            return job;
        });
        when(jobRepository.findById("ws")).thenAnswer(inv -> Optional.ofNullable(stored.get()));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(treatmentRepository.findById("t1"))
                .thenReturn(Optional.of(beforePhotos), Optional.of(beforePhotos), Optional.of(withPhotos));
        when(treatmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(translator.translate(anyString(), any(), anyList()))
                .thenReturn(Map.of("title", Map.of("en", "Manicure")));

        service.enqueueTreatments("ws", List.of("t1"));

        ArgumentCaptor<BookslotTreatment> saved = ArgumentCaptor.forClass(BookslotTreatment.class);
        verify(treatmentRepository).save(saved.capture());
        assertEquals(List.of("/api/photo.jpg"), saved.getValue().getResultAssetPaths());
        assertEquals("/api/photo.jpg", saved.getValue().getCoverAssetPath());
        assertEquals("Manicure", saved.getValue().getTitlesByLocale().get("en"));
    }

    @Test
    void resolveSourceLocale_doesNotTrustEnglishUiWhenTaglineIsUkrainian() {
        String uk = "Бачу тебе і світ по особливому";
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setContentSourceLocale("en")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", uk, "en", uk)));
        assertEquals("uk", WorkspaceTranslateAllService.resolveSourceLocale(workspace));
    }

    @Test
    void run_requiresPolicyWhenManualLocalesExist() {
        BookslotWorkspace workspace = workspaceWithTagline("ws")
                .setManualLocalesByField(new LinkedHashMap<>(Map.of("tagline", List.of("de"))));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));

        assertThrows(TranslationPolicyRequiredException.class, () -> service.run("ws"));
        verify(jobRepository, never()).save(any());
    }

    @Test
    void run_acceptsRememberedPolicyFromRequest() {
        BookslotWorkspace workspace = workspaceWithTagline("ws")
                .setManualLocalesByField(new LinkedHashMap<>(Map.of("tagline", List.of("de"))));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws")).thenReturn(List.of());
        when(jobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(jobRepository.findById("ws")).thenReturn(Optional.empty());

        service.run("ws", new TranslationRunRequest()
                .setRetranslatePolicy("KEEP_MANUAL")
                .setRememberRetranslatePolicy(true));

        assertEquals("KEEP_MANUAL", workspace.getContentRetranslatePolicy());
        verify(jobRepository).save(any());
    }

    @Test
    void run_deferredExecutorLeavesJobRunning() {
        TaskExecutor deferred = task -> { };
        service = new WorkspaceTranslateAllService(
                jobRepository,
                workspaceRepository,
                treatmentRepository,
                workspaceGuard,
                new OwnerCopyTranslationService(translator),
                deferred);
        BookslotWorkspace workspace = workspaceWithTagline("ws");
        when(jobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(jobRepository.findById("ws")).thenReturn(Optional.empty());
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws")).thenReturn(List.of());

        TranslationJobDto result = service.run("ws");

        assertEquals("RUNNING", result.getStatus());
        assertEquals(0, result.getDone());
        assertEquals(1, result.getTotal());
        verify(translator, never()).translate(anyString(), any(), anyList());
    }

    private static BookslotWorkspace workspaceWithTagline(String id) {
        return new BookslotWorkspace()
                .setId(id)
                .setContentSourceLocale("uk")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", "Запишіть сет")));
    }

    private static BookslotTranslationJob copyJob(BookslotTranslationJob job) {
        return new BookslotTranslationJob()
                .setId(job.getId())
                .setStatus(job.getStatus())
                .setDone(job.getDone())
                .setTotal(job.getTotal())
                .setMessage(job.getMessage())
                .setCurrentKind(job.getCurrentKind())
                .setCurrentLabel(job.getCurrentLabel())
                .setPendingUnits(job.getPendingUnits() == null ? new ArrayList<>() : new ArrayList<>(job.getPendingUnits()))
                .setForceTranslate(job.getForceTranslate());
    }
}
