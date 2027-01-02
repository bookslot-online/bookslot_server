package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.ShopProductDTO;
import com.panasiuk.pidkati.model.shop.ShopCatalogSort;
import com.panasiuk.pidkati.model.shop.ShopProductCategory;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;
import com.panasiuk.pidkati.service.shop.ShopCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shop/products")
@RequiredArgsConstructor
public class ShopPublicRestController {

    private final ShopCatalogService shopCatalogService;

    @GetMapping
    public List<ShopProductDTO> list(
            @RequestParam("city") String cityId,
            @RequestParam("category") ShopProductCategory category,
            @RequestParam(value = "filter", required = false) ShopProductFilterCategory filter,
            @RequestParam(value = "q", required = false) String searchQuery,
            @RequestParam(value = "catalogSort", required = false) ShopCatalogSort catalogSort) {
        return shopCatalogService.listCatalog(cityId, category, filter, searchQuery, catalogSort);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ShopProductDTO> getOne(
            @PathVariable("id") String id,
            @RequestParam("city") String cityId) {
        return shopCatalogService.findActiveInCity(id, cityId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/options")
    public List<ShopProductDTO> listAllowedOptions(
            @PathVariable("id") String id,
            @RequestParam("city") String cityId) {
        return shopCatalogService.listAllowedExtrasForProduct(id, cityId);
    }
}
