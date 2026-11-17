package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.CreateShopProductReviewRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopProductReviewDTO;
import com.panasiuk.pidkati.dto.shop.UpdateShopProductReviewRequestDTO;
import com.panasiuk.pidkati.service.shop.ShopProductReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@RestController
@RequestMapping("/api/v1/shop/reviews")
@RequiredArgsConstructor
public class ShopProductReviewRestController {

    private final ShopProductReviewService shopProductReviewService;

    @GetMapping
    public List<ShopProductReviewDTO> list(
            @RequestParam("productId") String productId,
            @RequestParam(value = "limit", defaultValue = "50") int limit) {
        return shopProductReviewService.listByProduct(productId, limit);
    }

    @PostMapping
    public ShopProductReviewDTO create(
            @Valid @RequestBody CreateShopProductReviewRequestDTO body,
            Authentication authentication) {
        return shopProductReviewService.create(body, requiredLogin(authentication));
    }

    @PatchMapping("/{reviewId}")
    public ShopProductReviewDTO update(
            @PathVariable("reviewId") String reviewId,
            @Valid @RequestBody UpdateShopProductReviewRequestDTO body,
            Authentication authentication) {
        return shopProductReviewService.updateOwn(reviewId, body, requiredLogin(authentication));
    }

    @DeleteMapping("/{reviewId}")
    public void delete(@PathVariable("reviewId") String reviewId, Authentication authentication) {
        shopProductReviewService.deleteOwn(reviewId, requiredLogin(authentication));
    }

    private String requiredLogin(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ResponseStatusException(UNAUTHORIZED, "Authentication required");
        }
        return authentication.getName();
    }
}

