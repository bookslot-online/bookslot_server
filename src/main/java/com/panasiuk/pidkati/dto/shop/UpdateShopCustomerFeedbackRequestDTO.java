package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateShopCustomerFeedbackRequestDTO {

  @NotBlank
  @Size(max = 32)
  private String status;

  @Size(max = 2000)
  private String staffNotes;
}
