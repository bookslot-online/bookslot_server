package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateReservationRequestDto;
import com.panasiuk.pidkati.dto.bookslot.HostLabelAvailabilityDto;
import com.panasiuk.pidkati.dto.bookslot.ReservationPublicDto;
import com.panasiuk.pidkati.dto.bookslot.StorefrontPublicDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentPublicDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspacePublicDto;
import com.panasiuk.pidkati.service.bookslot.BookslotHostLabelService;
import com.panasiuk.pidkati.service.bookslot.BookslotReservationService;
import com.panasiuk.pidkati.service.bookslot.BookslotStorefrontService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/bookslot/public")
@RequiredArgsConstructor
public class BookslotPublicRestController {

    private final BookslotStorefrontService storefrontService;
    private final BookslotReservationService reservationService;
    private final BookslotHostLabelService hostLabelService;

    @GetMapping("/host-labels/{label}/available")
    public HostLabelAvailabilityDto hostLabelAvailable(@PathVariable String label) {
        return hostLabelService.availability(label);
    }

    @GetMapping("/workspaces/by-host/{hostLabel}")
    public WorkspacePublicDto workspaceByHost(@PathVariable String hostLabel) {
        return storefrontService.workspaceByHost(hostLabel);
    }

    @GetMapping("/storefront")
    public StorefrontPublicDto storefront(@RequestParam String workspaceId) {
        return storefrontService.storefront(workspaceId);
    }

    @GetMapping("/treatments")
    public List<TreatmentPublicDto> treatments(@RequestParam String workspaceId) {
        return storefrontService.treatments(workspaceId);
    }

    @PostMapping("/reservations:request")
    public ReservationPublicDto requestReservation(@RequestBody CreateReservationRequestDto request) {
        return reservationService.requestReservation(request);
    }
}