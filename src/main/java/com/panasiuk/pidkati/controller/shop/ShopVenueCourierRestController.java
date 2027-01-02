package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.ShopVenueCourierDTO;
import com.panasiuk.pidkati.service.shop.ShopOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shop/venue/couriers")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('VENUE','ADMIN','SUPERADMIN')")
public class ShopVenueCourierRestController {

    private final ShopOrderService shopOrderService;

    @GetMapping
    public List<ShopVenueCourierDTO> list(Authentication authentication) {
        return shopOrderService.listVenueCouriers(authentication.getName());
    }
}
