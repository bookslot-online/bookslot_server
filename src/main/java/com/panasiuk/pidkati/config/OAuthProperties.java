package com.panasiuk.pidkati.config;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@NoArgsConstructor
@Accessors(chain = true)
@Component
@ConfigurationProperties(prefix = "oauth")
public class OAuthProperties {

    private String frontendUrl;
    private OAuthGoogleProperties google = new OAuthGoogleProperties();
    private OAuthAppleProperties apple = new OAuthAppleProperties();
}
