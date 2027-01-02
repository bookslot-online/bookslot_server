package com.panasiuk.pidkati.dto.users;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * DTO for authentication response.
 * 
 * @param error optional error code like LOGIN_TAKEN, REGISTRATION_REJECTED
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class AuthResponseDTO {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String accessToken;
    private SanitizedUserDTO user;
    private String error;
    private boolean newUser;
}
