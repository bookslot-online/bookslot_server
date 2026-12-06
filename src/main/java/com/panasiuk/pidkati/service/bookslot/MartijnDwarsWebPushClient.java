package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.config.bookslot.BookslotNotificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Urgency;
import org.apache.http.HttpResponse;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Component;

import java.security.Security;

@Slf4j
@Component
@RequiredArgsConstructor
public class MartijnDwarsWebPushClient implements WebPushClient {

    private final BookslotNotificationProperties notificationProperties;

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    @Override
    public int send(String endpoint, String p256dh, String auth, String payloadJson) throws Exception {
        BookslotNotificationProperties.Webpush webpush = notificationProperties.getWebpush();
        PushService pushService = new PushService(
                webpush.getVapidPublicKey(),
                webpush.getVapidPrivateKey(),
                webpush.getSubject());
        Notification notification = new Notification(
                endpoint,
                p256dh,
                auth,
                payloadJson,
                Urgency.HIGH);
        HttpResponse response = pushService.send(notification);
        int status = response.getStatusLine().getStatusCode();
        if (status < 200 || status >= 300) {
            log.warn("Web push HTTP {} for {}", status, endpoint);
        }
        return status;
    }
}
