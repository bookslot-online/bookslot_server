package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Staff request to add one or more lines (with selected add-on options) to an
 * existing venue order. Allowed only while the order is NEW or PREPARING.
 */
@Getter
@Setter
public class AddVenueOrderLinesRequestDTO {

    @NotEmpty
    @Valid
    private List<CreateShopOrderLineDTO> lines;
}
