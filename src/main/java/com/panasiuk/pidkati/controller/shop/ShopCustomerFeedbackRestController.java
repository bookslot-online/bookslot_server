package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.CreateShopCustomerFeedbackRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopCustomerFeedbackDTO;
import com.panasiuk.pidkati.model.shop.ShopCustomerFeedback;
import com.panasiuk.pidkati.security.SecurityRoleUtils;
import com.panasiuk.pidkati.service.shop.ShopCustomerFeedbackFileService;
import com.panasiuk.pidkati.service.shop.ShopCustomerFeedbackService;
import com.panasiuk.pidkati.service.shop.ShopCityAliases;
import com.panasiuk.pidkati.service.shop.ShopStaffCityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@RestController
@RequestMapping("/api/v1/shop/feedback")
@RequiredArgsConstructor
public class ShopCustomerFeedbackRestController {

  private static final Set<String> STAFF_ROLES = Set.of("ADMIN", "SUPERADMIN");

  private final ShopCustomerFeedbackService feedbackService;
  private final ShopCustomerFeedbackFileService fileService;
  private final ShopStaffCityService shopStaffCityService;

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ShopCustomerFeedbackDTO create(
      @Valid @ModelAttribute CreateShopCustomerFeedbackRequestDTO body,
      @RequestParam(value = "screenshots", required = false) List<MultipartFile> screenshots,
      Authentication authentication) {
    return feedbackService.create(body, screenshots, requiredLogin(authentication));
  }

  @GetMapping("/me")
  public List<ShopCustomerFeedbackDTO> listOwn(Authentication authentication) {
    return feedbackService.listOwn(requiredLogin(authentication));
  }

  @GetMapping("/{feedbackId}/screenshots/{filename}")
  public ResponseEntity<byte[]> screenshot(
      @PathVariable String feedbackId,
      @PathVariable String filename,
      Authentication authentication) {
    String login = requiredLogin(authentication);
    boolean isStaff = SecurityRoleUtils.resolveRoles(authentication).stream().anyMatch(STAFF_ROLES::contains);
    boolean isSuperAdmin = SecurityRoleUtils.resolveRoles(authentication).contains("SUPERADMIN");
    ShopCustomerFeedback feedback = feedbackService.findForScreenshotAccess(feedbackId, login, isStaff);
    if (isStaff && !isStaffAllowed(feedback, login, isSuperAdmin)) {
      throw new ResponseStatusException(FORBIDDEN, "Feedback is outside your branch scope");
    }
    byte[] bytes = fileService.readScreenshot(feedbackId, filename);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_TYPE, fileService.contentTypeForFilename(filename))
        .body(bytes);
  }

  private boolean isStaffAllowed(ShopCustomerFeedback feedback, String login, boolean superAdmin) {
    String actorBranch = shopStaffCityService.getStaffBranchIdOrNull(login);
    if (actorBranch != null) {
      if (superAdmin) {
        String actorCity = ShopCityAliases.cityIdForBranch(actorBranch);
        return actorCity != null && ShopCityAliases.sameCity(actorCity, feedback.getCityId());
      }
      return actorBranch.equals(feedback.getBranchId());
    }
    String actorCity = shopStaffCityService.getStaffCityIdOrNull(login);
    if (actorCity != null) {
      return ShopCityAliases.sameCity(actorCity, feedback.getCityId());
    }
    return true;
  }

  private String requiredLogin(Authentication authentication) {
    if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
      throw new ResponseStatusException(UNAUTHORIZED, "Authentication required");
    }
    return authentication.getName();
  }
}
