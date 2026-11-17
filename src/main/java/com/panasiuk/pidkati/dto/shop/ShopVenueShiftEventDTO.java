package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

@Getter
@Setter
@Accessors(chain = true)
public class ShopVenueShiftEventDTO {

    private String type;
    private String login;
    private String role;
    private LocalDateTime at;
    private String byLogin;
    private String replacedByLogin;
}
