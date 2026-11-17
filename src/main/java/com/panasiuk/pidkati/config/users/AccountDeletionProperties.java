package com.panasiuk.pidkati.config.users;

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
@ConfigurationProperties(prefix = "app.account-deletion")
public class AccountDeletionProperties {

    private int gracePeriodDays = 30;
}
