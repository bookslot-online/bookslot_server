package com.panasiuk.pidkati.config.bookslot;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "bookslot.google-calendar")
public class GoogleCalendarProperties {

    private String clientId = "";
    private String clientSecret = "";
    private String redirectUri = "http://localhost:9999/api/v1/bookslot/admin/calendar/google/callback";
    private String publicApiOrigin = "http://localhost:9999";
    private String frontendIntegrationsUrl = "http://localhost:3000/admin/integrations";
    private String watchUrl = "http://localhost:9999/api/v1/bookslot/calendar/google/notifications";
}
