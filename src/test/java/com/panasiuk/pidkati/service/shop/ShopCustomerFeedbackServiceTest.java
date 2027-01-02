package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.CreateShopCustomerFeedbackRequestDTO;
import com.panasiuk.pidkati.dto.shop.UpdateShopCustomerFeedbackRequestDTO;
import com.panasiuk.pidkati.model.shop.ShopCustomerFeedback;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopCustomerFeedbackRepository;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("null")
class ShopCustomerFeedbackServiceTest {

  private ShopCustomerFeedbackRepository feedbackRepository;
  private ShopOrderRepository orderRepository;
  private UserRepository userRepository;
  private ShopCustomerFeedbackFileService fileService;
  private ShopCustomerFeedbackService service;

  @BeforeEach
  void setUp() {
    feedbackRepository = mock(ShopCustomerFeedbackRepository.class);
    orderRepository = mock(ShopOrderRepository.class);
    userRepository = mock(UserRepository.class);
    fileService = mock(ShopCustomerFeedbackFileService.class);
    service = new ShopCustomerFeedbackService(
        feedbackRepository, orderRepository, userRepository, fileService);
  }

  @Test
  void listForStaff_filtersByBranchWhenActorBranchSet() {
    ShopCustomerFeedback branchFeedback = new ShopCustomerFeedback()
        .setId("f1")
        .setBranchId("cz_praha_vrsovice")
        .setCityId("cz_praha")
        .setStatus(ShopCustomerFeedback.STATUS_OPEN)
        .setActive(true);
    when(feedbackRepository.findByBranchIdAndActiveTrueOrderByCreatedAtDesc("cz_praha_vrsovice"))
        .thenReturn(List.of(branchFeedback));

    List<com.panasiuk.pidkati.dto.shop.ShopCustomerFeedbackDTO> result =
        service.listForStaff("cz_praha", "cz_praha_vrsovice", "ALL", false);

    assertEquals(1, result.size());
    assertEquals("f1", result.getFirst().getId());
  }

  @Test
  void updateForStaff_rejectsOutsideBranchScope() {
    ShopCustomerFeedback feedback = new ShopCustomerFeedback()
        .setId("f2")
        .setBranchId("cz_praha_holesovice")
        .setCityId("cz_praha")
        .setActive(true);
    when(feedbackRepository.findByIdAndActiveTrue("f2")).thenReturn(Optional.of(feedback));

    UpdateShopCustomerFeedbackRequestDTO body = new UpdateShopCustomerFeedbackRequestDTO();
    body.setStatus(ShopCustomerFeedback.STATUS_RESOLVED);

    assertThrows(
        ResponseStatusException.class,
        () -> service.updateForStaff("f2", body, "cz_praha", "cz_praha_vrsovice", false));
  }

  @Test
  void updateForStaff_rejectsLeavingTerminalStatus() {
    ShopCustomerFeedback feedback = new ShopCustomerFeedback()
        .setId("f3")
        .setBranchId("cz_praha_vrsovice")
        .setCityId("cz_praha")
        .setStatus(ShopCustomerFeedback.STATUS_DISMISSED)
        .setActive(true);
    when(feedbackRepository.findByIdAndActiveTrue("f3")).thenReturn(Optional.of(feedback));

    UpdateShopCustomerFeedbackRequestDTO body = new UpdateShopCustomerFeedbackRequestDTO();
    body.setStatus(ShopCustomerFeedback.STATUS_IN_PROGRESS);

    ResponseStatusException ex = assertThrows(
        ResponseStatusException.class,
        () -> service.updateForStaff("f3", body, "cz_praha", "cz_praha_vrsovice", false));
    assertEquals(400, ex.getStatusCode().value());
  }

  @Test
  void create_usesUserProfileName() {
    when(userRepository.findById("user1"))
        .thenReturn(Optional.of(new User()
            .setLogin("user1")
            .setFirstName("Anna")
            .setLastName("Test")
            .setEmail("anna@example.com")));
    when(fileService.saveScreenshots(any(), any())).thenReturn(List.of());
    when(feedbackRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    CreateShopCustomerFeedbackRequestDTO body = new CreateShopCustomerFeedbackRequestDTO();
    body.setCategory(ShopCustomerFeedback.CATEGORY_WEBSITE);
    body.setSubject("Checkout broken");
    body.setMessage("Broken checkout page does not open");
    body.setCityId("cz_praha");
    body.setBranchId("cz_praha_vrsovice");

    var dto = service.create(body, List.of(), "user1");
    assertEquals("Anna Test", dto.getAuthorName());
    assertEquals("cz_praha_vrsovice", dto.getBranchId());
  }

  @Test
  void findForScreenshotAccess_allowsStaffWithoutAuthorMatch() {
    ShopCustomerFeedback feedback = new ShopCustomerFeedback()
        .setId("f3")
        .setAuthorLogin("customer1")
        .setBranchId("cz_praha_vrsovice")
        .setCityId("cz_praha")
        .setActive(true);
    when(feedbackRepository.findByIdAndActiveTrue("f3")).thenReturn(Optional.of(feedback));

    ShopCustomerFeedback result = service.findForScreenshotAccess("f3", "admin1", true);
    assertEquals("f3", result.getId());
  }

  @Test
  void findForScreenshotAccess_rejectsNonAuthorWhenNotStaff() {
    ShopCustomerFeedback feedback = new ShopCustomerFeedback()
        .setId("f4")
        .setAuthorLogin("customer1")
        .setActive(true);
    when(feedbackRepository.findByIdAndActiveTrue("f4")).thenReturn(Optional.of(feedback));

    assertThrows(
        ResponseStatusException.class,
        () -> service.findForScreenshotAccess("f4", "other-user", false));
  }

  @Test
  void findForScreenshotAccess_allowsAuthorWhenNotStaff() {
    ShopCustomerFeedback feedback = new ShopCustomerFeedback()
        .setId("f5")
        .setAuthorLogin("customer1")
        .setActive(true);
    when(feedbackRepository.findByIdAndActiveTrue("f5")).thenReturn(Optional.of(feedback));

    ShopCustomerFeedback result = service.findForScreenshotAccess("f5", "customer1", false);
    assertEquals("f5", result.getId());
  }
}
