package com.panasiuk.pidkati.config;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@NoArgsConstructor
@Accessors(chain = true)
public class OAuthGoogleProperties {

    private String clientId;
    private String clientSecret;
    private String redirectUri;
}
