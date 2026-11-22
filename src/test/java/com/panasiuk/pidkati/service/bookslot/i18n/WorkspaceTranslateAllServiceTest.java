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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @BeforeEach
    void setUp() {
        savedJobs.clear();
        service = new WorkspaceTranslateAllService(
                jobRepository,
                workspaceRepository,
                treatmentRepository,
                workspaceGuard,
                new OwnerCopyTranslationService(translator));
    }

    @Test
    void run_firstPassPersistsRunningThenDone() {
        BookslotWorkspace workspace = workspaceWithTagline("ws");
        BookslotTreatment treatment = new BookslotTreatment()
                .setId("t1")
                .setWorkspaceId("ws")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Манікюр")));
        when(jobRepository.save(any())).thenAnswer(inv -> {
            BookslotTranslationJob job = inv.getArgument(0);
            savedJobs.add(copyJob(job));
            return job;
        });
        when(jobRepository.findById("ws")).thenReturn(Optional.empty());
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(workspace));
        when(workspaceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc("ws")).thenReturn(List.of(treatment));
        when(treatmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(translator.translate(anyString(), any(), anyList()))
                .thenReturn(Map.of("tagline", Map.of("en", "Book your set")));

        TranslationJobDto result = service.run("ws");

        verify(workspaceGuard).assertCanAccessWorkspace("ws");
        assertEquals("DONE", result.getStatus());
        assertEquals(2, result.getTotal());
        assertEquals(2, result.getDone());
        assertEquals("RUNNING", savedJobs.get(0).getStatus());
        assertEquals(0, savedJobs.get(0).getDone());
        assertEquals(2, savedJobs.get(0).getTotal());
        assertEquals("DONE", savedJobs.get(savedJobs.size() - 1).getStatus());
        verify(translator, atLeastOnce()).translate(anyString(), any(), anyList());
    }

    @Test
    void run_whileRunningReturnsExistingJobAndSkipsTranslator() {
        BookslotTranslationJob running = new BookslotTranslationJob()
                .setId("ws")
                .setStatus("RUNNING")
                .setDone(1)
                .setTotal(3);
        when(jobRepository.findById("ws")).thenReturn(Optional.of(running));

        TranslationJobDto result = service.run("ws");

        verify(workspaceGuard).assertCanAccessWorkspace("ws");
        assertEquals("RUNNING", result.getStatus());
        assertEquals(1, result.getDone());
        assertEquals(3, result.getTotal());
        verify(translator, never()).translate(anyString(), anyString(), anyList());
        verify(jobRepository, never()).save(any());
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
                .setMessage(job.getMessage());
    }
}
