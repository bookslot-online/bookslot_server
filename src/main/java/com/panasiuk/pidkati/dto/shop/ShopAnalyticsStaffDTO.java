package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * Staff member entry for the analytics filter dropdown.
 */
@Getter
@Setter
@Accessors(chain = true)
public class ShopAnalyticsStaffDTO {

    private String login;
    private String firstName;
    private String lastName;
    private List<String> roles;
}
