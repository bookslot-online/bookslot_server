package com.panasiuk.pidkati.service.bookslot.i18n;

import com.panasiuk.pidkati.config.gemini.GeminiProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeminiFlashTranslatorTest {

    private HttpServer server;
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicReference<byte[]> responseBody = new AtomicReference<>(new byte[0]);
    private final AtomicReference<String> requestPath = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> apiKeyHeader = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requestPath.set(exchange.getRequestURI().toString());
            apiKeyHeader.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = responseBody.get();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void happyPathParsesCandidateJson() {
        responseBody.set(geminiEnvelope("{\"heroKicker\":{\"en\":\"Book your set\"}}"));
        OwnerCopyTranslator translator = translator();

        Map<String, Map<String, String>> result = translator.translate(
                "uk",
                "Velvet",
                List.of(new TranslationField("heroKicker", "Запишіть сет", "hero kicker")));

        assertEquals(Map.of("heroKicker", Map.of("en", "Book your set")), result);
        String path = requestPath.get();
        assertEquals("/v1beta/models/gemini-2.0-flash:generateContent", path);
        assertEquals("test-key", apiKeyHeader.get());
        String body = requestBody.get();
        assertTrue(body.contains("\"responseMimeType\":\"application/json\"")
                || body.contains("\"responseMimeType\": \"application/json\""));
        assertTrue(body.contains("uk"));
        assertTrue(body.contains("hero kicker"));
        assertTrue(body.contains("heroKicker"));
        assertTrue(
                !body.contains("do not translate this name"),
                "prompt must not forbid translating salon name");
        assertTrue(body.contains("salonTitle") || body.toLowerCase().contains("salon name"));
        assertTrue(body.toLowerCase().contains("city"));
        for (String locale : AppLocales.ALL) {
            assertTrue(body.contains(locale), "prompt should list locale " + locale);
        }
        assertTrue(body.contains("<fieldId>"));
        assertTrue(body.contains("<locale>"));
        assertTrue(body.contains("no extra keys"));
    }

    @Test
    void emptyCandidatesThrowsTranslationFailed() {
        responseBody.set("""
                {"candidates":[]}
                """.getBytes(StandardCharsets.UTF_8));
        OwnerCopyTranslator translator = translator();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                translator.translate("uk", "Velvet", List.of(
                        new TranslationField("heroKicker", "text", "role"))));
        assertTrue(ex.getMessage().contains("TRANSLATION_FAILED"));
    }

    @Test
    void malformedInnerJsonThrows() {
        responseBody.set(geminiEnvelope("{not-json"));
        OwnerCopyTranslator translator = translator();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                translator.translate("uk", "Velvet", List.of(
                        new TranslationField("heroKicker", "text", "role"))));
        assertTrue(ex.getMessage().contains("TRANSLATION_FAILED"));
    }

    @Test
    void http429ThrowsTranslationFailed() {
        status.set(429);
        responseBody.set("{\"error\":\"rate limited\"}".getBytes(StandardCharsets.UTF_8));
        OwnerCopyTranslator translator = translator();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                translator.translate("uk", "Velvet", List.of(
                        new TranslationField("heroKicker", "text", "role"))));
        assertTrue(ex.getMessage().contains("TRANSLATION_FAILED"));
    }

    private OwnerCopyTranslator translator() {
        GeminiProperties properties = new GeminiProperties();
        properties.setApiKey("test-key");
        properties.setModel("gemini-2.0-flash");
        int port = server.getAddress().getPort();
        return new GeminiFlashTranslator(
                WebClient.builder(),
                properties,
                "http://127.0.0.1:" + port);
    }

    private static byte[] geminiEnvelope(String innerText) {
        String escaped = innerText
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
        String json = """
                {"candidates":[{"content":{"parts":[{"text":"%s"}]}}]}
                """.formatted(escaped);
        return json.getBytes(StandardCharsets.UTF_8);
    }
}
