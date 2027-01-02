package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.dto.shop.DeliveryAddressDTO;
import com.panasiuk.pidkati.dto.users.UserDeliveryAddressBookDTO;
import com.panasiuk.pidkati.dto.users.UserDeliveryAddressMutationRequest;
import com.panasiuk.pidkati.service.users.UserDeliveryAddressBookService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users/me/delivery-address-book")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class UserDeliveryAddressBookRestController {

    private final UserDeliveryAddressBookService userDeliveryAddressBookService;

    @GetMapping
    public UserDeliveryAddressBookDTO get(Authentication authentication) {
        return userDeliveryAddressBookService.getOrEmpty(authentication.getName());
    }

    /** Saves the primary address from the account page. */
    @PutMapping
    public UserDeliveryAddressBookDTO savePrimary(
            @Valid @RequestBody DeliveryAddressDTO body, Authentication authentication) {
        return userDeliveryAddressBookService.savePrimaryAddress(authentication.getName(), body);
    }

    @PostMapping("/addresses")
    public UserDeliveryAddressBookDTO createAddress(
            @Valid @RequestBody UserDeliveryAddressMutationRequest body, Authentication authentication) {
        return userDeliveryAddressBookService.addAddress(
                authentication.getName(), body.getAddress(), body.getPrimary());
    }

    @PutMapping("/addresses/{addressId}")
    public UserDeliveryAddressBookDTO updateAddress(
            @PathVariable String addressId,
            @Valid @RequestBody UserDeliveryAddressMutationRequest body,
            Authentication authentication) {
        return userDeliveryAddressBookService.updateAddress(
                authentication.getName(), addressId, body.getAddress(), body.getPrimary());
    }

    @DeleteMapping("/addresses/{addressId}")
    public UserDeliveryAddressBookDTO deleteAddress(
            @PathVariable String addressId, Authentication authentication) {
        return userDeliveryAddressBookService.deleteAddress(authentication.getName(), addressId);
    }
}
