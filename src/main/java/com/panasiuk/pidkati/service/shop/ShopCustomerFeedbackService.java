package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.CreateShopCustomerFeedbackRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopCustomerFeedbackDTO;
import com.panasiuk.pidkati.dto.shop.UpdateShopCustomerFeedbackRequestDTO;
import com.panasiuk.pidkati.model.shop.ShopCustomerFeedback;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopCustomerFeedbackRepository;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class ShopCustomerFeedbackService {

  private static final Set<String> ALLOWED_CATEGORIES = Set.of(
      ShopCustomerFeedback.CATEGORY_WEBSITE,
      ShopCustomerFeedback.CATEGORY_STAFF,
      ShopCustomerFeedback.CATEGORY_ORDER,
      ShopCustomerFeedback.CATEGORY_OTHER);

  private static final Set<String> TERMINAL_STATUSES = Set.of(
      ShopCustomerFeedback.STATUS_RESOLVED,
      ShopCustomerFeedback.STATUS_DISMISSED);

  private static final Set<String> ALLOWED_STATUSES = Set.of(
      ShopCustomerFeedback.STATUS_OPEN,
      ShopCustomerFeedback.STATUS_IN_PROGRESS,
      ShopCustomerFeedback.STATUS_RESOLVED,
      ShopCustomerFeedback.STATUS_DISMISSED);

  private final ShopCustomerFeedbackRepository feedbackRepository;
  private final ShopOrderRepository orderRepository;
  private final UserRepository userRepository;
  private final ShopCustomerFeedbackFileService fileService;

  public ShopCustomerFeedbackDTO create(
      CreateShopCustomerFeedbackRequestDTO body,
      List<MultipartFile> screenshots,
      String authorLogin) {
    String category = normalizeCategory(body.getCategory());
    String message = body.getMessage() != null ? body.getMessage().trim() : "";
    if (message.isBlank()) {
      throw new IllegalArgumentException("message is required");
    }
    if (message.length() < 20) {
      throw new IllegalArgumentException("message must be at least 20 characters");
    }
    String subject = body.getSubject() != null ? body.getSubject().trim() : "";
    if (subject.isBlank()) {
      throw new IllegalArgumentException("subject is required");
    }

    String orderId = normalizeOptional(body.getOrderId());
    Scope scope = resolveScope(body.getCityId(), body.getBranchId(), orderId, authorLogin);

    String feedbackId = UUID.randomUUID().toString();
    List<String> screenshotPaths = fileService.saveScreenshots(feedbackId, screenshots);

    ShopCustomerFeedback feedback = new ShopCustomerFeedback()
        .setId(feedbackId)
        .setAuthorLogin(authorLogin)
        .setAuthorName(resolveAuthorName(authorLogin))
        .setCityId(scope.cityId)
        .setBranchId(scope.branchId)
        .setCategory(category)
        .setSubject(subject)
        .setMessage(message)
        .setOrderId(orderId)
        .setScreenshotPaths(screenshotPaths)
        .setStatus(ShopCustomerFeedback.STATUS_OPEN)
        .setActive(true)
        .setCreatedAt(LocalDateTime.now())
        .setUpdatedAt(LocalDateTime.now());

    ShopCustomerFeedback saved = feedbackRepository.save(feedback);
    return toDto(saved, false);
  }

  public List<ShopCustomerFeedbackDTO> listOwn(String authorLogin) {
    return feedbackRepository.findByAuthorLoginAndActiveTrueOrderByCreatedAtDesc(authorLogin)
        .stream()
        .map(f -> toDto(f, false))
        .toList();
  }

  public List<ShopCustomerFeedbackDTO> listForStaff(
      String actorCityId, String actorBranchId, String statusFilter, boolean superAdmin) {
    List<ShopCustomerFeedback> all = loadScopedFeedback(actorCityId, actorBranchId, superAdmin);
    String normalizedStatus = normalizeStatusFilter(statusFilter);
    return all.stream()
        .filter(f -> normalizedStatus == null || Objects.equals(normalizedStatus, f.getStatus()))
        .map(f -> toDto(f, true))
        .toList();
  }

  public ShopCustomerFeedbackDTO updateForStaff(
      String feedbackId,
      UpdateShopCustomerFeedbackRequestDTO body,
      String actorCityId,
      String actorBranchId,
      boolean superAdmin) {
    ShopCustomerFeedback feedback = feedbackRepository.findByIdAndActiveTrue(feedbackId)
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Feedback not found"));
    if (!isWithinStaffScope(feedback, actorCityId, actorBranchId, superAdmin)) {
      throw new ResponseStatusException(FORBIDDEN, "Feedback is outside your branch scope");
    }

    String status = normalizeStatus(body.getStatus());
    String currentStatus = normalizeStatus(feedback.getStatus());
    if (TERMINAL_STATUSES.contains(currentStatus) && !currentStatus.equals(status)) {
      throw new ResponseStatusException(
          BAD_REQUEST, "Terminal feedback status cannot be changed: " + currentStatus);
    }
    feedback.setStatus(status);
    if (body.getStaffNotes() != null) {
      feedback.setStaffNotes(body.getStaffNotes().trim());
    }
    if (ShopCustomerFeedback.STATUS_RESOLVED.equals(status) || ShopCustomerFeedback.STATUS_DISMISSED.equals(status)) {
      feedback.setResolvedAt(LocalDateTime.now());
    } else {
      feedback.setResolvedAt(null);
    }
    feedback.setUpdatedAt(LocalDateTime.now());

    return toDto(feedbackRepository.save(feedback), true);
  }

  public ShopCustomerFeedback findForScreenshotAccess(String feedbackId, String login, boolean staffAccess) {
    ShopCustomerFeedback feedback = feedbackRepository.findByIdAndActiveTrue(feedbackId)
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Feedback not found"));
    if (staffAccess) {
      return feedback;
    }
    if (!login.equals(feedback.getAuthorLogin())) {
      throw new ResponseStatusException(FORBIDDEN, "You can view only your feedback screenshots");
    }
    return feedback;
  }

  public void anonymizeForDeletedUser(String login) {
    List<ShopCustomerFeedback> authored = feedbackRepository.findByAuthorLoginAndActiveTrueOrderByCreatedAtDesc(login);
    if (authored.isEmpty()) {
      return;
    }
    for (ShopCustomerFeedback feedback : authored) {
      feedback.setAuthorLogin("deleted")
          .setAuthorName("Deleted user")
          .setUpdatedAt(LocalDateTime.now());
    }
    feedbackRepository.saveAll(authored);
  }

  private List<ShopCustomerFeedback> loadScopedFeedback(
      String actorCityId, String actorBranchId, boolean superAdmin) {
    String branch = normalizeBranch(actorBranchId);
    if (branch != null) {
      if (superAdmin) {
        String city = ShopCityAliases.cityIdForBranch(branch);
        if (city != null) {
          return feedbackRepository.findByCityIdAndActiveTrueOrderByCreatedAtDesc(city);
        }
      }
      return feedbackRepository.findByBranchIdAndActiveTrueOrderByCreatedAtDesc(branch);
    }
    String city = normalizeCity(actorCityId);
    if (city != null) {
      return feedbackRepository.findByCityIdAndActiveTrueOrderByCreatedAtDesc(city);
    }
    return feedbackRepository.findByActiveTrueOrderByCreatedAtDesc();
  }

  private boolean isWithinStaffScope(
      ShopCustomerFeedback feedback, String actorCityId, String actorBranchId, boolean superAdmin) {
    String actorBranch = normalizeBranch(actorBranchId);
    if (actorBranch != null) {
      if (superAdmin) {
        String actorCity = ShopCityAliases.cityIdForBranch(actorBranch);
        return actorCity != null && ShopCityAliases.sameCity(actorCity, feedback.getCityId());
      }
      return Objects.equals(actorBranch, normalizeBranch(feedback.getBranchId()));
    }
    String actorCity = normalizeCity(actorCityId);
    if (actorCity != null) {
      return ShopCityAliases.sameCity(actorCity, feedback.getCityId());
    }
    return true;
  }

  private Scope resolveScope(String requestCityId, String requestBranchId, String orderId, String authorLogin) {
    if (orderId != null) {
      ShopOrder order = orderRepository.findById(orderId)
          .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
      if (order.getCustomerUserLogin() != null && !order.getCustomerUserLogin().equals(authorLogin)) {
        throw new IllegalArgumentException("Order does not belong to you");
      }
      String cityId = normalizeCity(order.getCityId());
      String branchId = normalizeBranch(order.getBranchId());
      if (cityId == null) {
        throw new IllegalArgumentException("Order is missing city context");
      }
      return new Scope(cityId, branchId);
    }

    String branchId = normalizeBranch(requestBranchId);
    String cityId = normalizeCity(requestCityId);
    if (branchId != null) {
      cityId = ShopCityAliases.cityIdForBranch(branchId);
    }
    if (cityId == null) {
      throw new IllegalArgumentException("cityId or branchId is required when orderId is not provided");
    }
    return new Scope(cityId, branchId);
  }

  private String resolveAuthorName(String authorLogin) {
    return userRepository.findById(authorLogin)
        .map(this::displayNameForUser)
        .orElse(authorLogin);
  }

  private String displayNameForUser(User user) {
    String first = user.getFirstName() != null ? user.getFirstName().trim() : "";
    String last = user.getLastName() != null ? user.getLastName().trim() : "";
    String combined = (first + " " + last).trim();
    if (!combined.isBlank()) {
      return combined;
    }
    if (user.getEmail() != null && !user.getEmail().isBlank()) {
      return user.getEmail().trim();
    }
    return user.getLogin();
  }

  private ShopCustomerFeedbackDTO toDto(ShopCustomerFeedback feedback, boolean forStaff) {
    ShopCustomerFeedbackDTO dto = new ShopCustomerFeedbackDTO();
    dto.setId(feedback.getId());
    dto.setAuthorLogin(feedback.getAuthorLogin());
    dto.setAuthorName(feedback.getAuthorName());
    if (forStaff) {
      applyAuthorContact(dto, feedback.getAuthorLogin());
    }
    dto.setCityId(feedback.getCityId());
    dto.setBranchId(feedback.getBranchId());
    dto.setCategory(feedback.getCategory());
    dto.setSubject(feedback.getSubject());
    dto.setMessage(feedback.getMessage());
    dto.setOrderId(feedback.getOrderId());
    dto.setScreenshotUrls(buildScreenshotUrls(feedback));
    dto.setStatus(feedback.getStatus());
    if (forStaff) {
      applyAuthorContact(dto, feedback.getAuthorLogin());
      dto.setStaffNotes(feedback.getStaffNotes());
    }
    dto.setCreatedAt(feedback.getCreatedAt());
    dto.setUpdatedAt(feedback.getUpdatedAt());
    dto.setResolvedAt(feedback.getResolvedAt());
    return dto;
  }

  private void applyAuthorContact(ShopCustomerFeedbackDTO dto, String authorLogin) {
    if (authorLogin == null || authorLogin.isBlank() || "deleted".equals(authorLogin)) {
      return;
    }
    userRepository.findById(authorLogin).ifPresent(user -> {
      if (user.getEmail() != null && !user.getEmail().isBlank()) {
        dto.setAuthorEmail(user.getEmail().trim());
      }
      if (user.getPhone() != null && !user.getPhone().isBlank()) {
        dto.setAuthorPhone(user.getPhone().trim());
      }
    });
  }

  private List<String> buildScreenshotUrls(ShopCustomerFeedback feedback) {
    if (feedback.getScreenshotPaths() == null || feedback.getScreenshotPaths().isEmpty()) {
      return List.of();
    }
    return feedback.getScreenshotPaths().stream()
        .map(path -> screenshotApiUrl(feedback.getId(), path))
        .collect(Collectors.toList());
  }

  private String screenshotApiUrl(String feedbackId, String storedPath) {
    String filename = storedPath;
    int slash = storedPath.lastIndexOf('/');
    if (slash >= 0 && slash < storedPath.length() - 1) {
      filename = storedPath.substring(slash + 1);
    }
    return "/api/v1/shop/feedback/" + feedbackId + "/screenshots/" + filename;
  }

  private String normalizeCategory(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("category is required");
    }
    String normalized = raw.trim().toUpperCase(Locale.ROOT);
    if (!ALLOWED_CATEGORIES.contains(normalized)) {
      throw new IllegalArgumentException("Unsupported category: " + raw);
    }
    return normalized;
  }

  private String normalizeStatus(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("status is required");
    }
    String normalized = raw.trim().toUpperCase(Locale.ROOT);
    if (!ALLOWED_STATUSES.contains(normalized)) {
      throw new IllegalArgumentException("Unsupported status: " + raw);
    }
    return normalized;
  }

  private String normalizeStatusFilter(String raw) {
    if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw.trim())) {
      return null;
    }
    return normalizeStatus(raw);
  }

  private String normalizeOptional(String raw) {
    if (raw == null) {
      return null;
    }
    String trimmed = raw.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private String normalizeCity(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    return ShopCityAliases.normalize(raw.trim());
  }

  private String normalizeBranch(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    return raw.trim();
  }

  private record Scope(String cityId, String branchId) {}
}
