package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Workspace-level service group names (admin catalog), separate from per-treatment locale maps. */
public final class BookslotTreatmentCategoryCatalog {

    private BookslotTreatmentCategoryCatalog() {
    }

    public static List<String> namesForLocale(BookslotWorkspace workspace, String locale) {
        if (workspace == null || locale == null || locale.isBlank()) {
            return List.of();
        }
        Map<String, List<String>> byLocale = workspace.getServiceGroupNamesByLocale();
        if (byLocale == null) {
            return List.of();
        }
        List<String> names = byLocale.get(locale);
        if (names == null || names.isEmpty()) {
            return List.of();
        }
        return List.copyOf(names);
    }

    public static boolean contains(BookslotWorkspace workspace, String locale, String name) {
        String needle = normalizeKey(name);
        if (needle.isEmpty()) {
            return false;
        }
        for (String existing : namesForLocale(workspace, locale)) {
            if (normalizeKey(existing).equals(needle)) {
                return true;
            }
        }
        return false;
    }

    public static void ensure(BookslotWorkspace workspace, String locale, String name) {
        String trimmed = StringUtils.trimToEmpty(name);
        if (workspace == null || locale == null || locale.isBlank() || trimmed.isEmpty()) {
            return;
        }
        if (contains(workspace, locale, trimmed)) {
            return;
        }
        Map<String, List<String>> byLocale = workspace.getServiceGroupNamesByLocale();
        if (byLocale == null) {
            byLocale = new LinkedHashMap<>();
            workspace.setServiceGroupNamesByLocale(byLocale);
        }
        List<String> names = byLocale.computeIfAbsent(locale, ignored -> new ArrayList<>());
        names.add(trimmed);
    }

    public static void rename(BookslotWorkspace workspace, String locale, String from, String to) {
        String next = StringUtils.trimToEmpty(to);
        if (workspace == null || locale == null || locale.isBlank()) {
            return;
        }
        Map<String, List<String>> byLocale = workspace.getServiceGroupNamesByLocale();
        if (byLocale == null) {
            return;
        }
        List<String> names = byLocale.get(locale);
        if (names == null || names.isEmpty()) {
            return;
        }
        String fromKey = normalizeKey(from);
        if (fromKey.isEmpty()) {
            return;
        }
        if (next.isEmpty()) {
            names.removeIf(item -> normalizeKey(item).equals(fromKey));
            return;
        }
        for (int i = 0; i < names.size(); i++) {
            if (normalizeKey(names.get(i)).equals(fromKey)) {
                names.set(i, next);
                return;
            }
        }
        if (!contains(workspace, locale, next)) {
            names.add(next);
        }
    }

    public static void remove(BookslotWorkspace workspace, String locale, String name) {
        rename(workspace, locale, name, "");
    }

    public static String normalizeKey(String name) {
        return StringUtils.trimToEmpty(name).toLowerCase(Locale.ROOT);
    }
}