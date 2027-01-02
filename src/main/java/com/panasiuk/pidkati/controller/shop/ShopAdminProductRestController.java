package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.ShopProductDTO;
import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.repository.shop.ShopProductRepository;
import com.panasiuk.pidkati.service.shop.ShopCatalogCopyService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shop/admin/products")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN')")
public class ShopAdminProductRestController {

    private final ShopProductRepository shopProductRepository;
    private final ShopCatalogCopyService shopCatalogCopyService;

    @GetMapping
    public List<ShopProductDTO> listAll() {
        return shopProductRepository.findAll().stream()
                .map(p -> ShopProductDTO.fromEntity(p, shopCatalogCopyService))
                .toList();
    }

    @PostMapping
    public ShopProductDTO create(@RequestBody ShopProductDTO dto) {
        ShopProduct saved = shopProductRepository.save(dto.toEntity(shopCatalogCopyService));
        return ShopProductDTO.fromEntity(saved, shopCatalogCopyService);
    }

    @PutMapping("/{id}")
    public ShopProductDTO replace(@PathVariable String id, @RequestBody ShopProductDTO dto) {
        if (!id.equals(dto.getId())) {
            throw new IllegalArgumentException("Path id and body id must match");
        }
        ShopProduct saved = shopProductRepository.save(dto.toEntity(shopCatalogCopyService));
        return ShopProductDTO.fromEntity(saved, shopCatalogCopyService);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        shopProductRepository.deleteById(id);
    }
}
