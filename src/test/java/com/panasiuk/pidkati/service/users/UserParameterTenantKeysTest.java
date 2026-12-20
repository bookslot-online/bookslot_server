package com.panasiuk.pidkati.service.users;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserParameterTenantKeysTest {

    @Test
    void stripRemovesWorkspaceKeys() {
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("language", "uk");
        in.put("workspaceId", "ws_b");
        in.put("bookslotWorkspaceId", "ws_b");
        Map<String, Object> out = UserParameterTenantKeys.stripClientOverrides(in);
        assertEquals("uk", out.get("language"));
        assertFalse(out.containsKey("workspaceId"));
        assertFalse(out.containsKey("bookslotWorkspaceId"));
    }

    @Test
    void stripRemovesOwnerUserIdCaseInsensitively() {
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("theme", "dark");
        in.put("ownerUserId", "attacker");
        in.put("WorkspaceId", "ws_b");
        Map<String, Object> out = UserParameterTenantKeys.stripClientOverrides(in);
        assertEquals("dark", out.get("theme"));
        assertFalse(out.containsKey("ownerUserId"));
        assertFalse(out.containsKey("WorkspaceId"));
        assertTrue(out.containsKey("theme"));
    }

    @Test
    void stripNullIncomingReturnsEmptyMap() {
        Map<String, Object> out = UserParameterTenantKeys.stripClientOverrides(null);
        assertTrue(out.isEmpty());
    }
}
