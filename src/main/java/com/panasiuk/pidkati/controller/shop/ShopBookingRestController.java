package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.BookingCheckoutResponseDTO;
import com.panasiuk.pidkati.dto.shop.CreateShopOrderRequestDTO;
import com.panasiuk.pidkati.service.shop.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Booking (pending order) checkout endpoint. CARD-only — cash on delivery continues to use
 * {@code POST /api/v1/shop/orders} for back-compat.
 */
@RestController
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ShopBookingRestController {

    private final BookingService bookingService;

    @PostMapping("/api/v1/shop/bookings:checkout")
    public BookingCheckoutResponseDTO checkout(
            @Valid @RequestBody CreateShopOrderRequestDTO body,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {
        return bookingService.checkout(body, authentication.getName(), idempotencyKey);
    }
}
