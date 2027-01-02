package com.panasiuk.pidkati.service.bookslot.i18n;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.config.gemini.GeminiProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class GeminiFlashTranslator implements OwnerCopyTranslator {

    static final String TRANSLATION_FAILED = "TRANSLATION_FAILED";
    private static final String DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com";
    private static final TypeReference<Map<String, Map<String, String>>> MAP_TYPE = new TypeReference<>() {
    };

    private final WebClient webClient;
    private final GeminiProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public GeminiFlashTranslator(WebClient.Builder webClientBuilder, GeminiProperties properties) {
        this(webClientBuilder, properties, DEFAULT_BASE_URL);
    }

    GeminiFlashTranslator(WebClient.Builder webClientBuilder, GeminiProperties properties, String baseUrl) {
        this.properties = properties;
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
    }

    @Override
    public Map<String, Map<String, String>> translate(String sourceLocale, String salonName, List<TranslationField> fields) {
        return translate(sourceLocale, salonName, fields, null);
    }

    @Override
    public Map<String, Map<String, String>> translate(
            String sourceLocale,
            String salonName,
            List<TranslationField> fields,
            List<String> targetLocales) {
        String apiKey = properties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(TRANSLATION_FAILED + ": Gemini API key is not configured");
        }
        String model = properties.getModel() == null || properties.getModel().isBlank()
                ? "gemini-3.1-flash-lite"
                : properties.getModel();
        Map<String, Object> requestBody = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", buildPrompt(sourceLocale, salonName, fields, targetLocales))))),
                "generationConfig", Map.of("responseMimeType", "application/json"));
        String raw = postGenerateContent(apiKey, model, requestBody);
        return parseTranslations(raw);
    }

    private String postGenerateContent(String apiKey, String model, Map<String, Object> requestBody) {
        WebClientResponseException last429or503 = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return webClient.post()
                        .uri("/v1beta/models/" + model + ":generateContent")
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block(Duration.ofSeconds(60));
            } catch (WebClientResponseException e) {
                int status = e.getStatusCode().value();
                if (status == 503 && attempt < 2) {
                    last429or503 = e;
                    try {
                        Thread.sleep(1500L * (attempt + 1));
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(TRANSLATION_FAILED + ": HTTP " + status, e);
                    }
                    continue;
                }
                String detail = status == 401
                        ? "Gemini API key rejected (401). Use an AI Studio key with the x-goog-api-key header."
                        : "HTTP " + status;
                throw new IllegalStateException(TRANSLATION_FAILED + ": " + detail, e);
            } catch (RuntimeException e) {
                String reason = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                throw new IllegalStateException(TRANSLATION_FAILED + ": request failed (" + reason + ")", e);
            }
        }
        int status = last429or503 == null ? 503 : last429or503.getStatusCode().value();
        throw new IllegalStateException(TRANSLATION_FAILED + ": HTTP " + status, last429or503);
    }

    private String buildPrompt(
            String sourceLocale,
            String salonName,
            List<TranslationField> fields,
            List<String> targetLocales) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Translate owner-facing salon copy.\n");
        prompt.append("Source locale: ").append(sourceLocale).append('\n');
        prompt.append("Translate every field into each target locale, including salon name (salonTitle) and city. ");
        prompt.append("Use the conventional local form of place names (Praha → Prague / Prag / Прага). ");
        prompt.append("Do not copy source-language wording into target locales.\n");
        if (salonName != null && !salonName.isBlank()) {
            prompt.append("Salon name to translate when present as a field: ").append(salonName).append('\n');
        }
        prompt.append("Field roles:\n");
        if (fields != null) {
            for (TranslationField field : fields) {
                prompt.append("- id=").append(field.id())
                        .append("; role=").append(field.role())
                        .append("; text=").append(field.sourceText())
                        .append('\n');
            }
        }
        String targets = targetLocales == null || targetLocales.isEmpty()
                ? String.join(", ", AppLocales.ALL)
                : String.join(", ", targetLocales);
        prompt.append("Target locales: ").append(targets).append('\n');
        prompt.append("Respond with a JSON object { \"<fieldId>\": { \"<locale>\": \"...\" } } with no extra keys.");
        return prompt.toString();
    }

    private Map<String, Map<String, String>> parseTranslations(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalStateException(TRANSLATION_FAILED + ": empty response");
        }
        try {
            JsonNode root = objectMapper.readTree(raw);
            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                throw new IllegalStateException(TRANSLATION_FAILED + ": empty candidates");
            }
            JsonNode parts = candidates.get(0).path("content").path("parts");
            if (!parts.isArray() || parts.isEmpty()) {
                throw new IllegalStateException(TRANSLATION_FAILED + ": empty candidates");
            }
            String text = parts.get(0).path("text").asText(null);
            if (text == null || text.isBlank()) {
                throw new IllegalStateException(TRANSLATION_FAILED + ": empty candidates");
            }
            Map<String, Map<String, String>> parsed = objectMapper.readValue(stripMarkdownFences(text), MAP_TYPE);
            return filterSupportedLocales(parsed);
        } catch (IllegalStateException e) {
            throw e;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(TRANSLATION_FAILED + ": malformed translation JSON", e);
        }
    }

    private static String stripMarkdownFences(String text) {
        String trimmed = text.trim();
        if (!trimmed.startsWith("```")) {
            return trimmed;
        }
        int firstNewline = trimmed.indexOf('\n');
        int lastFence = trimmed.lastIndexOf("```");
        if (firstNewline >= 0 && lastFence > firstNewline) {
            return trimmed.substring(firstNewline + 1, lastFence).trim();
        }
        return trimmed;
    }

    private static Map<String, Map<String, String>> filterSupportedLocales(Map<String, Map<String, String>> parsed) {
        Map<String, Map<String, String>> filtered = new LinkedHashMap<>();
        if (parsed == null) {
            return filtered;
        }
        for (Map.Entry<String, Map<String, String>> field : parsed.entrySet()) {
            Map<String, String> locales = new LinkedHashMap<>();
            if (field.getValue() != null) {
                for (Map.Entry<String, String> locale : field.getValue().entrySet()) {
                    if (AppLocales.isSupported(locale.getKey()) && locale.getValue() != null) {
                        locales.put(locale.getKey(), locale.getValue());
                    }
                }
            }
            filtered.put(field.getKey(), locales);
        }
        return filtered;
    }
}
