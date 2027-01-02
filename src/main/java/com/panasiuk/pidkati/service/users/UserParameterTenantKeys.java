package com.panasiuk.pidkati.service.users;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class UserParameterTenantKeys {

    private static final Set<String> BLOCKED = Set.of(
        "workspaceid", "bookslotworkspaceid", "owneruserid");

    private UserParameterTenantKeys() {
    }

    public static Map<String, Object> stripClientOverrides(Map<String, Object> incoming) {
        if (incoming == null) {
            return Map.of();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        incoming.forEach((k, v) -> {
            if (k != null && !BLOCKED.contains(k.toLowerCase(Locale.ROOT))) {
                out.put(k, v);
            }
        });
        return out;
    }
}
