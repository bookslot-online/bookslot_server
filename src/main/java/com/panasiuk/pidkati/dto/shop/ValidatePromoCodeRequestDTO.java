package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ValidatePromoCodeRequestDTO {

    @NotBlank
    private String code;

    /** City (venue) of the order; the code's city must match. */
    @NotBlank
    private String cityId;

    /** Selected branch of the order (optional); when the code is branch-scoped it must match. */
    private String branchId;

    @PositiveOrZero
    private long subtotalCents;

    @PositiveOrZero
    private long deliveryFeeCents;
}
