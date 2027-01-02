package com.panasiuk.pidkati.controller.admin;

import com.panasiuk.pidkati.dto.shop.CreateShopPromoCodeRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopPromoCodeDTO;
import com.panasiuk.pidkati.dto.shop.UpdateShopPromoCodeRequestDTO;
import com.panasiuk.pidkati.security.SecurityRoleUtils;
import com.panasiuk.pidkati.service.shop.ShopPromoCodeService;
import com.panasiuk.pidkati.service.shop.ShopStaffCityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * CRUD for promo codes. Accessible to venue staff and administrators so cashiers can create and
 * manage discounts directly from the venue workspace. Only SUPERADMIN may choose which branch a
 * code applies to; every other role is automatically scoped to the branch where they work.
 */
@RestController
@RequestMapping("/api/v1/admin/shop/promo-codes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('VENUE','ADMIN','SUPERADMIN')")
public class AdminShopPromoCodeRestController {

    private final ShopPromoCodeService shopPromoCodeService;
    private final ShopStaffCityService shopStaffCityService;

    @GetMapping
    public List<ShopPromoCodeDTO> list(Authentication authentication) {
        return shopPromoCodeService.list(actorCityId(authentication));
    }

    @GetMapping("/{id}")
    public ShopPromoCodeDTO get(@PathVariable String id, Authentication authentication) {
        return shopPromoCodeService.get(id, actorCityId(authentication))
                .orElseThrow(() -> new IllegalArgumentException("Promo code not found: " + id));
    }

    @PostMapping
    public ShopPromoCodeDTO create(@Valid @RequestBody CreateShopPromoCodeRequestDTO body, Authentication authentication) {
        return shopPromoCodeService.create(body, actorCityId(authentication), actorBranchId(authentication),
                isSuperAdmin(authentication));
    }

    @PutMapping("/{id}")
    public ShopPromoCodeDTO update(@PathVariable String id, @Valid @RequestBody UpdateShopPromoCodeRequestDTO body,
                                   Authentication authentication) {
        return shopPromoCodeService.update(id, body, actorCityId(authentication), actorBranchId(authentication),
                isSuperAdmin(authentication));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id, Authentication authentication) {
        shopPromoCodeService.delete(id, actorCityId(authentication));
    }

    /**
     * Resolves the caller's city for scoping. VENUE staff (and any admin with a staff city
     * assignment) are scoped to that city; a global SUPERADMIN/ADMIN without a staff city
     * returns {@code null} meaning "all cities".
     */
    private String actorCityId(Authentication authentication) {
        return shopStaffCityService.getStaffCityIdOrNull(authentication.getName());
    }

    /** The caller's assigned branch (філія), or {@code null} when not branch-specific. */
    private String actorBranchId(Authentication authentication) {
        return shopStaffCityService.getStaffBranchIdOrNull(authentication.getName());
    }

    /** Only SUPERADMIN may freely choose the promo's branch; everyone else is auto-scoped. */
    private boolean isSuperAdmin(Authentication authentication) {
        return SecurityRoleUtils.resolveRoles(authentication).contains("SUPERADMIN");
    }
}
