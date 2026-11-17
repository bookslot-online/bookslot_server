package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.CreateShopOrderRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopCheckoutOptionsDTO;
import com.panasiuk.pidkati.dto.shop.ShopOrderDTO;
import com.panasiuk.pidkati.service.shop.ShopOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shop/orders")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ShopCustomerOrderRestController {

    private final ShopOrderService shopOrderService;

    @PostMapping
    public ShopOrderDTO create(@Valid @RequestBody CreateShopOrderRequestDTO body, Authentication authentication) {
        return shopOrderService.createOrder(body, authentication.getName());
    }

    @GetMapping("/me")
    public List<ShopOrderDTO> mine(Authentication authentication) {
        return shopOrderService.listMine(authentication.getName());
    }

    @GetMapping("/checkout-options")
    public ShopCheckoutOptionsDTO checkoutOptions(Authentication authentication) {
        return shopOrderService.checkoutOptions(authentication.getName());
    }
}
