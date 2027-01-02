package com.panasiuk.pidkati.service.security;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlSanitizerTest {

    private final HtmlSanitizer sanitizer = new HtmlSanitizerImpl();

    @Test
    void keepsAllowlistedTagsAndSafeHttpHref() {
        String clean = sanitizer.sanitizeOwnerHtml(
                "<p>Hi <strong>there</strong></p><ul><li>one</li></ul><a href=\"https://ok.example\">ok</a>");
        assertTrue(clean.contains("<p>"));
        assertTrue(clean.contains("<strong>there</strong>"));
        assertTrue(clean.contains("<ul>"));
        assertTrue(clean.contains("<li>one</li>"));
        assertTrue(clean.contains("https://ok.example"));
    }

    @Test
    void stripsScriptsAndUnsafeHrefs() {
        String html = "<p>Hi</p><script>alert(1)</script><a href=\"javascript:alert(1)\">x</a>"
                + "<a href=\"https://ok.example\">ok</a>";
        String clean = sanitizer.sanitizeOwnerHtml(html);
        assertTrue(clean.contains("Hi"));
        assertFalse(clean.toLowerCase().contains("script"));
        assertFalse(clean.toLowerCase().contains("javascript"));
        assertTrue(clean.contains("https://ok.example"));
    }

    @Test
    void allowsRelativeMailtoAndTelHrefs() {
        String clean = sanitizer.sanitizeOwnerHtml(
                "<a href=\"/salon/foo\">rel</a><a href=\"mailto:a@b.c\">mail</a><a href=\"tel:+123\">call</a>");
        assertTrue(clean.contains("href=\"/salon/foo\"") || clean.contains("href=/salon/foo"));
        assertTrue(clean.contains("mailto:a@b.c"));
        assertTrue(clean.contains("tel:+123"));
    }

    @Test
    void sanitizeMapSanitizesEachValue() {
        Map<String, String> in = new LinkedHashMap<>();
        in.put("uk", "<p>Ok</p><script>x</script>");
        in.put("en", null);
        Map<String, String> out = sanitizer.sanitizeOwnerHtmlMap(in);
        assertTrue(out.get("uk").contains("Ok"));
        assertFalse(out.get("uk").toLowerCase().contains("script"));
        assertEquals("", out.get("en"));
    }

    @Test
    void nullAndBlankBecomeEmpty() {
        assertEquals("", sanitizer.sanitizeOwnerHtml(null));
        assertEquals("", sanitizer.sanitizeOwnerHtml("   "));
    }
}
