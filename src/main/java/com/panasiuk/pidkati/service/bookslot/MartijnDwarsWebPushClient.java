package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.config.bookslot.BookslotNotificationProperties;
import lombok.RequiredArgsConstructor;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.apache.http.HttpResponse;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Security;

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
                payloadJson.getBytes(StandardCharsets.UTF_8));
        HttpResponse response = pushService.send(notification);
        return response.getStatusLine().getStatusCode();
    }
}
