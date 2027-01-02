package com.panasiuk.pidkati.controller.shop.crud;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopPaymentStatus;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Admin generic-CRUD for {@link ShopOrder} (used by /protected/admin).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/crud/shop-order")
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN')")
public class ShopOrderCRUDRestController {

    private final ShopOrderRepository shopOrderRepository;

    @PostMapping("/create")
    public String create(@RequestBody ShopOrder body) {
        if (body.getId() == null || body.getId().isBlank()) {
            body.setId(UUID.randomUUID().toString());
        }
        if (body.getItems() == null) {
            body.setItems(new ArrayList<>());
        }
        if (body.getFulfillmentStatus() == null) {
            body.setFulfillmentStatus(ShopFulfillmentStatus.NEW);
        }
        if (body.getPaymentStatus() == null) {
            body.setPaymentStatus(ShopPaymentStatus.UNPAID);
        }
        LocalDateTime now = LocalDateTime.now();
        if (body.getCreatedAt() == null) {
            body.setCreatedAt(now);
        }
        body.setUpdatedAt(now);
        return shopOrderRepository.save(body).getId();
    }

    @PostMapping("/update")
    public String update(@RequestBody ShopOrder body) {
        if (body.getId() == null || body.getId().isBlank()) {
            throw new IllegalArgumentException("id is required");
        }
        ShopOrder existing = shopOrderRepository.findById(body.getId())
                .orElseThrow(() -> new IllegalStateException("Cannot find shop order: " + body.getId()));
        if (body.getCreatedAt() == null) {
            body.setCreatedAt(existing.getCreatedAt());
        }
        body.setUpdatedAt(LocalDateTime.now());
        return shopOrderRepository.save(body).getId();
    }

    @GetMapping("/findById/{id}")
    public ShopOrder findById(@PathVariable String id) {
        return shopOrderRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Cannot find shop order: " + id));
    }

    @GetMapping("/findAll")
    public List<ShopOrder> findAll() {
        return shopOrderRepository.findAll();
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteById(@PathVariable String id) {
        shopOrderRepository.deleteById(id);
    }
}
