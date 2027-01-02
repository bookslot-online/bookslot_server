package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ShopCustomerFeedbackDTO {

  private String id;
  private String authorLogin;
  private String authorName;
  private String authorEmail;
  private String authorPhone;
  private String cityId;
  private String branchId;
  private String category;
  private String subject;
  private String message;
  private String orderId;
  private List<String> screenshotUrls = new ArrayList<>();
  private String status;
  private String staffNotes;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private LocalDateTime resolvedAt;
}
