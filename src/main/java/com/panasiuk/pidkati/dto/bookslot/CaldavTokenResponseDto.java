package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class CaldavTokenResponseDto {
    private String serverUrl;
    private String username;
    private String password;
    private int tokenVersion;
}
