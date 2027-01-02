package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.CourierPatchShopOrderDTO;
import com.panasiuk.pidkati.dto.shop.ShopOrderDTO;
import com.panasiuk.pidkati.security.SecurityRoleUtils;
import com.panasiuk.pidkati.service.shop.ShopOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shop/courier/orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COURIER','ADMIN','SUPERADMIN')")
public class ShopCourierOrderRestController {

    private final ShopOrderService shopOrderService;

    @GetMapping
    public List<ShopOrderDTO> list(Authentication authentication) {
        return shopOrderService.listCourierOrders(
                authentication.getName(),
                SecurityRoleUtils.resolveRoles(authentication));
    }

    @PatchMapping("/{id}/status")
    public ShopOrderDTO patch(
            @PathVariable("id") String id,
            @RequestBody CourierPatchShopOrderDTO body,
            Authentication authentication) {
        return shopOrderService.patchCourierOrder(
                id,
                body,
                authentication.getName(),
                SecurityRoleUtils.resolveRoles(authentication));
    }
}
