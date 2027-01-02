package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class AddShopVenueShiftMemberRequestDTO {

    @NotBlank
    private String login;
    @NotBlank
    private String role;
}
