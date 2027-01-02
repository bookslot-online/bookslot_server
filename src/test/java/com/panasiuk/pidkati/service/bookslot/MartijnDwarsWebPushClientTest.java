package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.config.bookslot.BookslotNotificationProperties;
import com.sun.net.httpserver.HttpServer;
import nl.martijndwars.webpush.Utils;
import org.bouncycastle.jce.ECNamedCurveTable;
import org.bouncycastle.jce.interfaces.ECPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jce.spec.ECNamedCurveParameterSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Security;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MartijnDwarsWebPushClientTest {

    private static final String VAPID_PUBLIC =
            "BP_0NMT72kY4kL8ge11YdKpwZNsJ44XyV1UUFtxiVGctinXG7Rjc2kbr6wt6uZUv5nm4dX8jkFl6i57sflaQ1w8";
    private static final String VAPID_PRIVATE = "-OiZLCKSYs4vhVhUfPsYlzM_6nVe8vubmQy-dswpZe8";

    private HttpServer server;
    private String userP256dh;
    private String userAuth;

    @BeforeEach
    void start() throws Exception {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
        ECNamedCurveParameterSpec parameterSpec = ECNamedCurveTable.getParameterSpec("prime256v1");
        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("ECDH", "BC");
        keyPairGenerator.initialize(parameterSpec);
        KeyPair pair = keyPairGenerator.generateKeyPair();
        byte[] encoded = Utils.encode((ECPublicKey) pair.getPublic());
        userP256dh = Base64.getUrlEncoder().withoutPadding().encodeToString(encoded);
        byte[] auth = new byte[16];
        new SecureRandom().nextBytes(auth);
        userAuth = Base64.getUrlEncoder().withoutPadding().encodeToString(auth);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void send_usesAes128GcmVapidWithoutLegacyCryptoKeyHeaders() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        server.createContext("/", exchange -> {
            exchange.getRequestHeaders().forEach((name, values) -> headers.put(name, new ArrayList<>(values)));
            exchange.sendResponseHeaders(201, -1);
            exchange.close();
            latch.countDown();
        });
        server.start();
        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/push";

        int status = client().send(endpoint, userP256dh, userAuth, "{\"title\":\"t\",\"body\":\"b\"}");
        assertTrue(latch.await(10, TimeUnit.SECONDS), "push HTTP never arrived");
        assertEquals(201, status);

        String encoding = first(headers, "Content-Encoding");
        String authorization = first(headers, "Authorization");
        assertEquals("aes128gcm", encoding.toLowerCase(Locale.ROOT));
        assertTrue(authorization.startsWith("vapid t="), authorization);
        assertTrue(authorization.contains(", k="), authorization);
        assertEquals("high", first(headers, "Urgency").toLowerCase(Locale.ROOT));
        assertEquals("604800", first(headers, "TTL"));
        assertFalse(headers.containsKey("Crypto-Key"), "aes128gcm must not send Crypto-Key (Apple rejects it)");
        assertFalse(headers.containsKey("Encryption"), "aes128gcm must not send Encryption");
    }

    @Test
    void send_rewritesFcmSendPathToWpBeforeLibraryPost() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<URI> requestUri = new AtomicReference<>();
        server.createContext("/", exchange -> {
            requestUri.set(exchange.getRequestURI());
            exchange.sendResponseHeaders(201, -1);
            exchange.close();
            latch.countDown();
        });
        server.start();
        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/fcm/send/subscription-token";

        int status = client().send(endpoint, userP256dh, userAuth, "{\"title\":\"t\",\"body\":\"b\"}");
        assertTrue(latch.await(10, TimeUnit.SECONDS), "push HTTP never arrived");
        assertEquals(201, status);
        String path = requestUri.get().getPath();
        assertTrue(path.contains("/wp/"), path);
        assertFalse(path.contains("/fcm/send/"), path);
    }

    @Test
    void send_returnsNon2xxStatus() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        server.createContext("/", exchange -> {
            byte[] body = "bad request".getBytes();
            exchange.sendResponseHeaders(400, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
            latch.countDown();
        });
        server.start();
        String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/push";

        int status = client().send(endpoint, userP256dh, userAuth, "{\"title\":\"t\",\"body\":\"b\"}");
        assertTrue(latch.await(10, TimeUnit.SECONDS), "push HTTP never arrived");
        assertEquals(400, status);
    }

    private MartijnDwarsWebPushClient client() {
        BookslotNotificationProperties properties = new BookslotNotificationProperties();
        properties.getWebpush().setVapidPublicKey(VAPID_PUBLIC);
        properties.getWebpush().setVapidPrivateKey(VAPID_PRIVATE);
        properties.getWebpush().setSubject("mailto:noreply@bookslot.online");
        return new MartijnDwarsWebPushClient(properties);
    }

    private static String first(Map<String, List<String>> headers, String name) {
        List<String> values = headers.get(name);
        return values == null || values.isEmpty() ? "" : values.get(0);
    }
}
