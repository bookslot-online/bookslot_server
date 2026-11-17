package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/**
 * Selected add-on option for one product line.
 */
@Getter
@Setter
public class CreateShopOrderSelectedOptionDTO {

    /** Optional semantic group id (e.g. addons, packaging, sauces). */
    private String groupId;

    @NotBlank
    private String optionProductId;

    /** Quantity per one base product unit. */
    @Positive
    private int quantity = 1;
}

