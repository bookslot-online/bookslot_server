package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.config.bookslot.BookslotNotificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Urgency;
import org.apache.http.Header;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.util.EntityUtils;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.Security;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class MartijnDwarsWebPushClient implements WebPushClient {

    static final int TTL_SECONDS = 7 * 24 * 60 * 60;
    private static final Set<String> SKIP_HEADERS = Set.of(
            "content-length",
            "host",
            "connection",
            "keep-alive",
            "proxy-connection",
            "transfer-encoding",
            "upgrade",
            "http2-settings",
            "crypto-key",
            "encryption");

    private final BookslotNotificationProperties notificationProperties;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_2)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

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
        String sendEndpoint = webPushEndpoint(endpoint);
        Notification notification = Notification.builder()
                .endpoint(sendEndpoint)
                .userPublicKey(p256dh)
                .userAuth(auth)
                .payload(payloadJson)
                .ttl(TTL_SECONDS)
                .urgency(Urgency.HIGH)
                .build();
        HttpPost post = pushService.preparePost(notification, Encoding.AES128GCM);
        byte[] body = post.getEntity() == null ? new byte[0] : EntityUtils.toByteArray(post.getEntity());
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(post.getURI().toString()))
                .timeout(Duration.ofSeconds(20))
                .POST(HttpRequest.BodyPublishers.ofByteArray(body));
        for (Header header : post.getAllHeaders()) {
            String name = header.getName();
            if (name == null || SKIP_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            request.header(name, header.getValue());
        }
        HttpResponse<String> response = httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        String responseBody = response.body() == null ? "" : response.body();
        if (responseBody.length() > 500) {
            responseBody = responseBody.substring(0, 500);
        }
        if (status >= 200 && status < 300) {
            log.info("Web push HTTP {} for {} body={}", status, sendEndpoint, responseBody);
        } else {
            log.warn("Web push HTTP {} for {} body={}", status, sendEndpoint, responseBody);
        }
        return status;
    }

    static String webPushEndpoint(String endpoint) {
        if (endpoint != null && endpoint.contains("fcm/send")) {
            return endpoint.replace("fcm/send", "wp");
        }
        return endpoint;
    }
}
