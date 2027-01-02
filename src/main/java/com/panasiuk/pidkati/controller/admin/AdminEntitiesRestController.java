package com.panasiuk.pidkati.controller.admin;

import com.panasiuk.pidkati.dto.admin.AdminEntityDTO;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.service.admin.FieldSpecBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin")
@CrossOrigin(origins = "http://localhost:3000", allowCredentials = "true")
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN')")
public class AdminEntitiesRestController {

    private final FieldSpecBuilder fieldSpecBuilder;

    @GetMapping("/get-entities")
    public List<AdminEntityDTO> getAdminEntities() {
        return List.of(
                new AdminEntityDTO(ShopProduct.class.getName(), "/api/v1/crud/shop-product", fieldSpecBuilder.fromClass(ShopProduct.class), Map.of()),
                new AdminEntityDTO(ShopOrder.class.getName(), "/api/v1/crud/shop-order", fieldSpecBuilder.fromClass(ShopOrder.class), Map.of()),
                new AdminEntityDTO(User.class.getName(), "/api/v1/crud/users", fieldSpecBuilder.fromClass(User.class), Map.of())
        );
    }

}
