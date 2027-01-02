package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.VenueCustomerLookupDTO;
import com.panasiuk.pidkati.service.shop.VenueCustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lets venue/admin staff look up a customer account by phone to pre-fill the
 * phone-order form. Read-only: never exposes password/email-verification data.
 *
 * <p>Always returns a lookup result (200): when no account exists the status is
 * {@code NONE} and {@code orderEligible}/{@code blockReason} still reflect the
 * blocklist so the operator knows whether a new order is allowed.
 *
 * <p>The lookup path uses a colon (Google AIP-style custom method) and is
 * declared fully on the method to avoid Spring MVC inserting a slash before
 * ":lookup".
 */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('VENUE','ADMIN','SUPERADMIN')")
public class ShopVenueCustomerRestController {

    private final VenueCustomerService venueCustomerService;

    @GetMapping("/api/v1/shop/venue/customers:lookup")
    public ResponseEntity<VenueCustomerLookupDTO> lookup(@RequestParam("phone") String phone) {
        return ResponseEntity.ok(venueCustomerService.lookupByPhone(phone));
    }
}
