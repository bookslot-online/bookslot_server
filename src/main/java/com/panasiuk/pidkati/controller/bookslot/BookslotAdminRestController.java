package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateAdminReservationDto;
import com.panasiuk.pidkati.dto.bookslot.CreateBusyBlockDto;
import com.panasiuk.pidkati.dto.bookslot.ReservationPublicDto;
import com.panasiuk.pidkati.dto.bookslot.UpdateReservationStatusDto;
import com.panasiuk.pidkati.service.bookslot.BookslotReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/bookslot/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminRestController {

    private final BookslotReservationService reservationService;

    @GetMapping("/reservations")
    public List<ReservationPublicDto> listReservations(
            @RequestParam String workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return reservationService.listForWorkspace(workspaceId, from, to);
    }

    @PostMapping("/reservations")
    public ReservationPublicDto createReservation(@RequestBody CreateAdminReservationDto body) {
        return reservationService.createAdminReservation(body);
    }

    @PostMapping("/reservations/blocks")
    public List<ReservationPublicDto> createBusyBlocks(@RequestBody CreateBusyBlockDto body) {
        return reservationService.createBusyBlocks(body);
    }

    @PatchMapping("/reservations/{id}")
    public ReservationPublicDto patchReservationStatus(
            @PathVariable String id,
            @RequestBody UpdateReservationStatusDto body) {
        if (body.getStatus() == null) {
            throw new IllegalArgumentException("status_required");
        }
        return reservationService.updateStatus(id, body.getStatus());
    }

    @DeleteMapping("/reservations/{id}")
    public void deleteReservation(@PathVariable String id) {
        reservationService.delete(id);
    }
}