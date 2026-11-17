package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.Valid;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class CreateShopOrderLineDTO {

    @NotBlank
    private String productId;

    @Positive
    private int quantity;

    @Valid
    private List<CreateShopOrderSelectedOptionDTO> selectedOptions = new ArrayList<>();
}
