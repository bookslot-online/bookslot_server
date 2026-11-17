package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/**
 * Staff request to attach one add-on option to an existing order line.
 * Allowed only while the order is NEW or PREPARING.
 */
@Getter
@Setter
public class AddVenueOrderLineOptionRequestDTO {

    @NotBlank
    private String optionProductId;

    /** Quantity per one base product unit. */
    @Positive
    private int quantity = 1;
}
