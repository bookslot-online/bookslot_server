package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.ValidatePromoCodeRequestDTO;
import com.panasiuk.pidkati.dto.shop.ValidatePromoCodeResponseDTO;
import com.panasiuk.pidkati.service.shop.ShopPromoCodeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customer-facing promo-code validation. Always returns HTTP 200 with {@code valid:false} and a
 * reason when a code is unusable, so the checkout UI can render the reason inline.
 */
@RestController
@RequestMapping("/api/v1/shop/promo-codes")
@RequiredArgsConstructor
public class ShopPromoCodeRestController {

    private final ShopPromoCodeService shopPromoCodeService;

    @PostMapping("/validate")
    @PreAuthorize("isAuthenticated()")
    public ValidatePromoCodeResponseDTO validate(
            @Valid @RequestBody ValidatePromoCodeRequestDTO body, Authentication authentication) {
        String customerUserId = authentication != null ? authentication.getName() : null;
        return shopPromoCodeService.validate(
                body.getCode(), body.getCityId(), body.getBranchId(), body.getSubtotalCents(), body.getDeliveryFeeCents(), customerUserId);
    }
}
