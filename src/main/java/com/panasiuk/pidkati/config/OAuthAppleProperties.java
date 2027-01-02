package com.panasiuk.pidkati.config;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@NoArgsConstructor
@Accessors(chain = true)
public class OAuthAppleProperties {

    private String clientId;
    private String teamId;
    private String keyId;
    private String privateKey;
    private String redirectUri;
}
