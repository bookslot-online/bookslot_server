package com.panasiuk.pidkati.service.security;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TurnstileHostnameAllowlistTest {

    @Test
    void emptyInputYieldsEmptyAllowlist() {
        assertTrue(TurnstileHostnameAllowlist.parse(null, false).isEmpty());
        assertTrue(TurnstileHostnameAllowlist.parse("  ", true).isEmpty());
    }

    @Test
    void splitsCommaSeparatedHostnames() {
        Set<String> parsed = TurnstileHostnameAllowlist.parse(
            " bookslot.online, WWW.bookslot.online ",
            false
        );

        assertEquals(Set.of("bookslot.online", "www.bookslot.online"), parsed);
    }

    @Test
    void productionRejectsLocalhostEntries() {
        Set<String> parsed = TurnstileHostnameAllowlist.parse(
            "bookslot.online,localhost,127.0.0.1,::1",
            true
        );

        assertEquals(Set.of("bookslot.online"), parsed);
        assertFalse(parsed.contains("localhost"));
    }

    @Test
    void localDevKeepsLocalhost() {
        Set<String> parsed = TurnstileHostnameAllowlist.parse("localhost,127.0.0.1", false);

        assertEquals(Set.of("localhost", "127.0.0.1"), parsed);
    }
}
