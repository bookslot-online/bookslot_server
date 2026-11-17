package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateReservationRequestDto;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotReservationServiceTest {

    @Mock
    private BookslotReservationRepository reservationRepository;
    @Mock
    private BookslotTreatmentRepository treatmentRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private BookslotPatronService patronService;
    @Mock
    private BookslotReservationPolicy reservationPolicy;

    @InjectMocks
    private BookslotReservationService service;

    @Test
    void requestReservation_persistsPendingReservation() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any())).thenReturn("ptr_demo");

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs");

        var dto = service.requestReservation(req);
        assertEquals("PENDING", dto.getStatus().name());

        ArgumentCaptor<com.panasiuk.pidkati.model.bookslot.BookslotReservation> cap =
                ArgumentCaptor.forClass(com.panasiuk.pidkati.model.bookslot.BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        assertEquals("Anna", cap.getValue().getGuestGivenName());
    }

    @Test
    void requestReservation_rejectsUnknownTreatment() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("missing")).thenReturn(Optional.empty());

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("missing")
                .setStartsAt("2026-12-01T10:00:00Z");

        assertThrows(ResponseStatusException.class, () -> service.requestReservation(req));
    }
}