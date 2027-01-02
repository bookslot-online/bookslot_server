package com.panasiuk.pidkati.model.shop;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "shop_customer_feedback")
public class ShopCustomerFeedback {

  public static final String CATEGORY_WEBSITE = "WEBSITE";
  public static final String CATEGORY_STAFF = "STAFF";
  public static final String CATEGORY_ORDER = "ORDER";
  public static final String CATEGORY_OTHER = "OTHER";

  public static final String STATUS_OPEN = "OPEN";
  public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
  public static final String STATUS_RESOLVED = "RESOLVED";
  public static final String STATUS_DISMISSED = "DISMISSED";

  @Id
  private String id;

  private String authorLogin;
  private String authorName;

  private String cityId;
  private String branchId;

  private String category;
  private String subject;
  private String message;
  private String orderId;

  private List<String> screenshotPaths = new ArrayList<>();

  private String status = STATUS_OPEN;
  private String staffNotes;

  private boolean active = true;

  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private LocalDateTime resolvedAt;
}
