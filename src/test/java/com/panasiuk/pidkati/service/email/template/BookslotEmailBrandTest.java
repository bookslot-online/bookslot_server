package com.panasiuk.pidkati.service.email.template;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotEmailBrandTest {

    private static final List<String> TEMPLATES = List.of(
            "mfa-code.html",
            "password-reset.html",
            "account-deletion-requested.html"
    );

    @Test
    void htmlTemplatesHaveBookslotBrandAndNoSushiboss() throws Exception {
        for (String name : TEMPLATES) {
            String html = Files.readString(
                    Path.of("src/main/resources/templates/email", name),
                    StandardCharsets.UTF_8);
            String lower = html.toLowerCase();
            assertFalse(lower.contains("sushiboss"), name + " still mentions sushiboss");
            assertFalse(html.contains("#a22c29"), name + " still uses SushiBoss red");
            assertFalse(lower.contains("dark only"), name + " still forces dark color scheme");
            assertTrue(html.contains("alt=\"Bookslot\""), name + " missing Bookslot logo alt");
            assertTrue(html.contains("#f7f3ef"), name + " missing page cream background");
            assertTrue(html.contains("#b8875a"), name + " missing Bookslot accent");
            assertTrue(html.contains("#1f1814"), name + " missing Bookslot text color");
            assertTrue(html.contains("© $year Bookslot."), name + " missing Bookslot copyright");
            assertTrue(html.contains("bookslot.online"), name + " missing bookslot.online");
        }
    }
}