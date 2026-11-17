package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class ShopVenueShiftStaffDTO {

    private String login;
    private String firstName;
    private String lastName;
    private List<String> roles;
}
