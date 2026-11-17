package com.panasiuk.pidkati.service.i18n;

import jakarta.validation.constraints.NotBlank;

/**
 * Internationalization service for backend translations
 * @author Denys Panasiuk
 */
public interface I18nService {
    
    /**
     * Get translation for key in specified locale
     * @param key Translation key (e.g., "waitlist.subject")
     * @param locale Locale code (uk, ru, en, de, fr, es, pt-BR, cs, pl)
     * @return Translated string or key if not found
     */
    String translate(@NotBlank String key, @NotBlank String locale);
    
    /**
     * Get translation for key in specified locale with fallback to English
     * @param key Translation key
     * @param locale Locale code
     * @return Translated string
     */
    String translateWithFallback(@NotBlank String key, @NotBlank String locale);
}
