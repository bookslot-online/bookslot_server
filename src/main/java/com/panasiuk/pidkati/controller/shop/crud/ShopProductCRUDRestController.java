package com.panasiuk.pidkati.controller.shop.crud;

import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.repository.shop.ShopProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Admin generic-CRUD for {@link ShopProduct} (used by /protected/admin).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/crud/shop-product")
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN')")
public class ShopProductCRUDRestController {

    private final ShopProductRepository shopProductRepository;

    @PostMapping("/create")
    public String create(@RequestBody ShopProduct body) {
        if (body.getId() == null || body.getId().isBlank()) {
            body.setId(UUID.randomUUID().toString());
        }
        return shopProductRepository.save(body).getId();
    }

    @PostMapping("/update")
    public String update(@RequestBody ShopProduct body) {
        if (body.getId() == null || body.getId().isBlank()) {
            throw new IllegalArgumentException("id is required");
        }
        return shopProductRepository.save(body).getId();
    }

    @GetMapping("/findById/{id}")
    public ShopProduct findById(@PathVariable String id) {
        return shopProductRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Cannot find shop product: " + id));
    }

    @GetMapping("/findAll")
    public List<ShopProduct> findAll() {
        return shopProductRepository.findAll();
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteById(@PathVariable String id) {
        shopProductRepository.deleteById(id);
    }
}
