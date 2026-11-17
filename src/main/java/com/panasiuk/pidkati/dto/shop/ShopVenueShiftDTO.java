package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class ShopVenueShiftDTO {

    private String id;
    private String cityId;
    private String startedByLogin;
    private LocalDateTime startedAt;
    /** {@code null} while the shift is active. */
    private LocalDateTime endedAt;
    private String endedByLogin;

    private List<ShopVenueShiftMemberDTO> members;
    private List<ShopVenueShiftEventDTO> events;
}
