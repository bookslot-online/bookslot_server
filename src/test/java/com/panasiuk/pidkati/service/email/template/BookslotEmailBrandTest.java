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

    @Test
    void passwordResetSubjectsUseBookslot() throws Exception {
        Path dir = Path.of("src/main/resources/i18n");
        try (var paths = Files.list(dir)) {
            List<Path> files = paths
                    .filter(p -> p.getFileName().toString().startsWith("email_")
                            && p.getFileName().toString().endsWith(".properties"))
                    .toList();
            assertFalse(files.isEmpty());
            for (Path file : files) {
                String body = Files.readString(file, StandardCharsets.UTF_8);
                String subject = body.lines()
                        .filter(line -> line.startsWith("passwordReset.subject="))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("missing passwordReset.subject in " + file));
                assertFalse(subject.toLowerCase().contains("sushiboss"), file + " subject still SushiBoss");
                assertTrue(subject.contains("Bookslot"), file + " subject missing Bookslot");
            }
        }
    }

    @Test
    void fromDefaultsAreBookslot() throws Exception {
        String java = Files.readString(
                Path.of("src/main/java/com/panasiuk/pidkati/service/email/impl/EmailServiceImpl.java"),
                StandardCharsets.UTF_8);
        assertTrue(java.contains("noreply@bookslot.online"));
        assertTrue(java.contains("fromName:Bookslot") || java.contains("${app.email.fromName:Bookslot}"));
        assertFalse(java.toLowerCase().contains("sushiboss"));

        Path ymlPath = Path.of("src/main/resources/application-dev.yml");
        if (Files.exists(ymlPath)) {
            String yml = Files.readString(ymlPath, StandardCharsets.UTF_8);
            int email = yml.indexOf("  email:");
            int next = yml.indexOf("  mfa:", email);
            String block = yml.substring(email, next);
            assertTrue(block.contains("from: noreply@bookslot.online"));
            assertTrue(block.contains("fromName: Bookslot"));
            assertFalse(block.toLowerCase().contains("sushiboss"));
        }
    }
}
