package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.AddShopVenueShiftMemberRequestDTO;
import com.panasiuk.pidkati.dto.shop.ReplaceShopVenueShiftMemberRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopVenueShiftDTO;
import com.panasiuk.pidkati.dto.shop.ShopVenueShiftStaffDTO;
import com.panasiuk.pidkati.dto.shop.StartShopVenueShiftRequestDTO;
import com.panasiuk.pidkati.service.shop.ShopVenueShiftService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Cashier shift lifecycle for a venue. The actor (cashier) is resolved server-side from the authentication.
 */
@RestController
@RequestMapping("/api/v1/shop/venue/shift")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('VENUE','ADMIN','SUPERADMIN')")
public class ShopVenueShiftRestController {

    private final ShopVenueShiftService shopVenueShiftService;

    /** Active shift for the caller's venue, or 204 if none. */
    @GetMapping
    public ResponseEntity<ShopVenueShiftDTO> getActive(Authentication authentication) {
        ShopVenueShiftDTO dto = shopVenueShiftService.getActiveShift(authentication.getName());
        return dto == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(dto);
    }

    /** Available shop staff (couriers / cashiers / cooks) for the caller's venue. */
    @GetMapping("/staff")
    public List<ShopVenueShiftStaffDTO> listStaff(Authentication authentication) {
        return shopVenueShiftService.listShiftStaff(authentication.getName());
    }

    @PostMapping("/start")
    public ShopVenueShiftDTO start(@Valid @RequestBody StartShopVenueShiftRequestDTO body, Authentication authentication) {
        return shopVenueShiftService.startShift(authentication.getName(), body);
    }

    @PostMapping("/end")
    public ShopVenueShiftDTO end(Authentication authentication) {
        return shopVenueShiftService.endShift(authentication.getName());
    }

    @PostMapping("/members")
    public ShopVenueShiftDTO addMember(@Valid @RequestBody AddShopVenueShiftMemberRequestDTO body, Authentication authentication) {
        return shopVenueShiftService.addMember(authentication.getName(), body);
    }

    @DeleteMapping("/members/{login}")
    public ShopVenueShiftDTO removeMember(@PathVariable("login") String login, Authentication authentication) {
        return shopVenueShiftService.removeMember(authentication.getName(), login);
    }

    @PostMapping("/members/{login}/replace")
    public ShopVenueShiftDTO replaceMember(
            @PathVariable("login") String login,
            @Valid @RequestBody ReplaceShopVenueShiftMemberRequestDTO body,
            Authentication authentication) {
        return shopVenueShiftService.replaceMember(authentication.getName(), login, body);
    }
}
