package com.panasiuk.pidkati.service.users.oauth;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class OAuthUserInfo {

    private OAuthProvider provider;
    private String subject;
    private String email;
    private boolean emailVerified;
    private String firstName;
    private String lastName;
    private String locale;
}
