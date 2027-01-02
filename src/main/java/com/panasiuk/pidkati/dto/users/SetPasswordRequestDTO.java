package com.panasiuk.pidkati.dto.users;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SetPasswordRequestDTO {

    private String password;
    private String currentPassword;
    private String mfaCode;
}
