package com.panasiuk.pidkati.config.bookslot;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.notifications")
public class BookslotNotificationProperties {

    private Sms sms = new Sms();

    @Getter
    @Setter
    public static class Sms {
        private boolean enabled = false;
    }
}
