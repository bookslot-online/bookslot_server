package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateShopCustomerFeedbackRequestDTO {

  @NotBlank
  @Size(max = 32)
  private String category;

  @Size(max = 120)
  private String subject;

  @NotBlank
  @Size(max = 4000)
  private String message;

  @Size(max = 64)
  private String orderId;

  @Size(max = 32)
  private String cityId;

  @Size(max = 64)
  private String branchId;
}
