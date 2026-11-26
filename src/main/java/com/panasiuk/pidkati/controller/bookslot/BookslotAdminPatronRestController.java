package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PatronAdminDto;
import com.panasiuk.pidkati.dto.bookslot.ReservationPublicDto;
import com.panasiuk.pidkati.repository.bookslot.BookslotPatronRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.service.bookslot.BookslotPatronService;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/bookslot/admin/patrons")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminPatronRestController {

    private final BookslotPatronService patronService;
    private final BookslotPatronRepository patronRepository;
    private final BookslotReservationRepository reservationRepository;
    private final BookslotWorkspaceGuard workspaceGuard;

    @GetMapping
    public List<PatronAdminDto> list(@RequestParam String workspaceId) {
        return patronService.list(workspaceId);
    }

    @GetMapping("/{id}")
    public PatronAdminDto get(@PathVariable String id) {
        return patronService.get(id);
    }

    @PostMapping
    public PatronAdminDto create(@RequestBody PatronAdminDto dto) {
        return patronService.create(dto);
    }

    @PatchMapping("/{id}")
    public PatronAdminDto patch(@PathVariable String id, @RequestBody PatronAdminDto body) {
        return patronService.patch(id, body);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        patronService.delete(id);
    }

    @GetMapping("/{id}/reservations")
    public List<ReservationPublicDto> reservations(@PathVariable String id) {
        var patron = patronRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "patron_not_found"));
        workspaceGuard.assertCanAccessWorkspace(patron.getWorkspaceId());
        return reservationRepository
                .findByWorkspaceIdAndGuestPhoneOrderByStartsAtDesc(patron.getWorkspaceId(), patron.getPhoneE164())
                .stream()
                .map(ReservationPublicDto::fromEntity)
                .toList();
    }

    @GetMapping("/{id}/stats")
    public Map<String, Long> stats(@PathVariable String id) {
        return Map.of("reservationCount", patronService.countReservationsForPatron(id));
    }
}