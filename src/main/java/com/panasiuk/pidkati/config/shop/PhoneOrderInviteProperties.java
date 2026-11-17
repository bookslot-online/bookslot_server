package com.panasiuk.pidkati.config.shop;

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
@ConfigurationProperties(prefix = "app.phone-order-invite")
public class PhoneOrderInviteProperties {

    /** Default 7 days. */
    private int tokenTtlSeconds = 604_800;
}
