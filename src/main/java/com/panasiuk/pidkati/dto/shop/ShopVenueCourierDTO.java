package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class ShopVenueCourierDTO {

    private String login;
    private String firstName;
    private String lastName;
    private String phone;
}
