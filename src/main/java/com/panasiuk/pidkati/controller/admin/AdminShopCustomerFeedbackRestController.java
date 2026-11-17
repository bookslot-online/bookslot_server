package com.panasiuk.pidkati.controller.admin;

import com.panasiuk.pidkati.dto.shop.ShopCustomerFeedbackDTO;
import com.panasiuk.pidkati.dto.shop.UpdateShopCustomerFeedbackRequestDTO;
import com.panasiuk.pidkati.security.SecurityRoleUtils;
import com.panasiuk.pidkati.service.shop.ShopCustomerFeedbackService;
import com.panasiuk.pidkati.service.shop.ShopStaffCityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/shop/feedback")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN')")
public class AdminShopCustomerFeedbackRestController {

  private final ShopCustomerFeedbackService feedbackService;
  private final ShopStaffCityService shopStaffCityService;

  @GetMapping
  public List<ShopCustomerFeedbackDTO> list(
      @RequestParam(value = "status", required = false) String status,
      Authentication authentication) {
    return feedbackService.listForStaff(
        actorCityId(authentication),
        actorBranchId(authentication),
        status,
        isSuperAdmin(authentication));
  }

  @PatchMapping("/{id}")
  public ShopCustomerFeedbackDTO update(
      @PathVariable String id,
      @Valid @RequestBody UpdateShopCustomerFeedbackRequestDTO body,
      Authentication authentication) {
    return feedbackService.updateForStaff(
        id,
        body,
        actorCityId(authentication),
        actorBranchId(authentication),
        isSuperAdmin(authentication));
  }

  private String actorCityId(Authentication authentication) {
    return shopStaffCityService.getStaffCityIdOrNull(authentication.getName());
  }

  private String actorBranchId(Authentication authentication) {
    return shopStaffCityService.getStaffBranchIdOrNull(authentication.getName());
  }

  private boolean isSuperAdmin(Authentication authentication) {
    return SecurityRoleUtils.resolveRoles(authentication).contains("SUPERADMIN");
  }
}
