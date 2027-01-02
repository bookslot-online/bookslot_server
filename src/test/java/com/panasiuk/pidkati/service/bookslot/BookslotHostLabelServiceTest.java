package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.HostLabelAvailabilityDto;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotHostLabelServiceTest {

    @Mock
    private BookslotWorkspaceRepository workspaceRepository;

    @InjectMocks
    private BookslotHostLabelService service;

    @Test
    void availability_invalidWhenTooShort() {
        HostLabelAvailabilityDto dto = service.availability("Ab");
        assertFalse(dto.isAvailable());
        assertEquals("invalid", dto.getReason());
    }

    @Test
    void availability_reservedAdmin() {
        HostLabelAvailabilityDto dto = service.availability("admin");
        assertFalse(dto.isAvailable());
        assertEquals("reserved", dto.getReason());
    }

    @Test
    void availability_takenWhenExists() {
        when(workspaceRepository.existsByHostLabel("velvetnails")).thenReturn(true);
        HostLabelAvailabilityDto dto = service.availability("velvetnails");
        assertFalse(dto.isAvailable());
        assertEquals("taken", dto.getReason());
    }

    @Test
    void availability_okWhenFree() {
        when(workspaceRepository.existsByHostLabel("marianails")).thenReturn(false);
        HostLabelAvailabilityDto dto = service.availability("marianails");
        assertTrue(dto.isAvailable());
        assertEquals("ok", dto.getReason());
    }

    @Test
    void normalize_lowercasesAndTrims() {
        assertEquals("marianails", service.normalize("  MariaNails  "));
    }
}
