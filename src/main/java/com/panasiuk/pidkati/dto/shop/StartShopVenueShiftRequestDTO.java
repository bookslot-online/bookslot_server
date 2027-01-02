package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class StartShopVenueShiftRequestDTO {

    @NotEmpty
    private List<Member> members;

    @Getter
    @Setter
    @Accessors(chain = true)
    public static class Member {
        private String login;
        private String role;
    }
}
