package com.panasiuk.pidkati.service.bookslot.i18n;

import java.util.List;
import java.util.Set;

public final class AppLocales {

    private AppLocales() {
    }

    public static final List<String> ALL = List.of(
            "uk", "ru", "en", "de", "fr", "es", "pt-BR", "cs", "pl");

    private static final Set<String> SUPPORTED = Set.copyOf(ALL);

    public static boolean isSupported(String locale) {
        return locale != null && SUPPORTED.contains(locale);
    }
}