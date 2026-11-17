package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

@Getter
@Setter
@Accessors(chain = true)
public class ShopVenueShiftMemberDTO {

    private String login;
    private String firstName;
    private String lastName;
    private String role;
    private LocalDateTime addedAt;
    /** {@code null} while the member is still on shift. */
    private LocalDateTime removedAt;
    /** Login of the member that replaced this one, if any. */
    private String replacedByLogin;
}
