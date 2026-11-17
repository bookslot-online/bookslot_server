package com.panasiuk.pidkati.service.i18n.impl;

import com.panasiuk.pidkati.service.i18n.I18nService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Implementation of i18n service using properties files
 * @author Denys Panasiuk
 */
@Slf4j
@Service
public class I18nServiceImpl implements I18nService {

    private static final String I18N_PATH = "i18n/";
    private static final String[] SUPPORTED_LOCALES = {"uk", "ru", "en", "de", "fr", "es", "pt-BR", "cs", "pl"};
    
    private final Map<String, Properties> translations = new HashMap<>();

    @PostConstruct
    public void init() {
        for (String locale : SUPPORTED_LOCALES) {
            try {
                Properties props = new Properties();
                String resourcePath = I18N_PATH + "email_" + locale + ".properties";
                ClassPathResource resource = new ClassPathResource(resourcePath);
                
                if (resource.exists()) {
                    try (InputStream is = resource.getInputStream();
                         InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                        props.load(reader);
                        translations.put(locale, props);
                        log.debug("Loaded translations for locale: {}", locale);
                    }
                } else {
                    log.warn("Translation file not found: {}", resourcePath);
                }
            } catch (IOException e) {
                log.error("Failed to load translations for locale: {}", locale, e);
            }
        }
    }

    @Override
    public String translate(String key, String locale) {
        String normalizedLocale = normalizeLocale(locale);
        Properties props = translations.get(normalizedLocale);
        
        if (props != null) {
            String value = props.getProperty(key);
            if (value != null) {
                return value;
            }
        }
        
        return key;
    }

    @Override
    public String translateWithFallback(String key, String locale) {
        String normalizedLocale = normalizeLocale(locale);
        Properties props = translations.get(normalizedLocale);
        
        if (props != null) {
            String value = props.getProperty(key);
            if (value != null) {
                return value;
            }
        }
        
        // Fallback to English
        Properties enProps = translations.get("en");
        if (enProps != null) {
            String value = enProps.getProperty(key);
            if (value != null) {
                return value;
            }
        }
        
        return key;
    }

    private String normalizeLocale(String locale) {
        if (locale == null || locale.isBlank()) {
            return "en";
        }
        String normalized = locale.toLowerCase().trim();
        if (normalized.startsWith("pt")) {
            return "pt-BR";
        }
        return normalized.length() > 2 ? normalized.substring(0, 2) : normalized;
    }
}
