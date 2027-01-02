package com.panasiuk.pidkati.service.email.template;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotEmailBrandTest {

    private static final List<String> TEMPLATES = List.of(
            "mfa-code.html",
            "password-reset.html",
            "account-deletion-requested.html",
            "new-booking.html",
            "existing-account.html"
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
            assertTrue(html.contains("www.bookslot.online"), name + " missing www.bookslot.online");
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
                assertFalse(body.toLowerCase().contains("sushiboss"), file + " still mentions SushiBoss");
                String phoneSms = body.lines()
                        .filter(line -> line.startsWith("phone.verification="))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("missing phone.verification in " + file));
                assertTrue(phoneSms.contains("Bookslot"), file + " SMS copy missing Bookslot");
            }
        }
    }

    @Test
    void inlineEmailIconIsBookslotNotSushiboss() throws Exception {
        Path emailLogo = Path.of("src/main/resources/email-logo.png");
        assertTrue(Files.exists(emailLogo), "email-logo.png must exist — EmailServiceImpl attaches it as cid:app-icon");
        byte[] png = Files.readAllBytes(emailLogo);
        assertTrue(png.length > 1000, "email-logo.png is too small to be the Bookslot wordmark");
        assertTrue(png[0] == (byte) 0x89 && png[1] == 0x50 && png[2] == 0x4E && png[3] == 0x47,
                "email-logo.png is not a PNG");
        BufferedImage img = ImageIO.read(emailLogo.toFile());
        assertEquals(998, img.getWidth(), "email-logo.png must be the Bookslot wordmark (998×254), not SushiBoss");
        assertEquals(254, img.getHeight(), "email-logo.png must be the Bookslot wordmark (998×254), not SushiBoss");
        assertNotEquals(280, img.getWidth(), "email-logo.png is still the SushiBoss 280×74 logo");
        assertTrue(
                hasAlphaNotFlatWhiteBackdrop(img),
                "email-logo.png must be the transparent wordmark (bookslot-logo-dark), not the light lockup with white fill");

        Path iconPng = Path.of("src/main/resources/icon.png");
        if (Files.exists(iconPng)) {
            BufferedImage icon = ImageIO.read(iconPng.toFile());
            assertEquals(512, icon.getWidth(), "icon.png must be the Bookslot mark, not the SushiBoss sushi icon");
            assertEquals(512, icon.getHeight(), "icon.png must be the Bookslot mark, not the SushiBoss sushi icon");
        }

        Path iconSvg = Path.of("src/main/resources/icon.svg");
        if (Files.exists(iconSvg)) {
            String svg = Files.readString(iconSvg, StandardCharsets.UTF_8).toLowerCase();
            assertFalse(svg.contains("sushiboss"), "icon.svg still branded SushiBoss");
            assertFalse(svg.contains("#d946ef"), "icon.svg still uses SushiBoss magenta");
            assertFalse(svg.contains("m30 42 q50 28 70 42"), "icon.svg still uses SushiBoss sushi path");
            assertTrue(svg.contains("#b8875a") || svg.contains("bookslot"),
                    "icon.svg fallback is not Bookslot-branded");
        }

        String java = Files.readString(
                Path.of("src/main/java/com/panasiuk/pidkati/service/email/impl/EmailServiceImpl.java"),
                StandardCharsets.UTF_8);
        int emailLogoIdx = java.indexOf("ClassPathResource(\"email-logo.png\")");
        int iconPngIdx = java.indexOf("ClassPathResource(\"icon.png\")");
        int iconSvgIdx = java.indexOf("ClassPathResource(\"icon.svg\")");
        assertTrue(emailLogoIdx >= 0, "EmailServiceImpl must attach email-logo.png");
        assertTrue(emailLogoIdx < iconPngIdx && iconPngIdx < iconSvgIdx,
                "email-logo.png must be preferred over icon.png/icon.svg");
        assertTrue(java.contains("addInline(\"app-icon\""));
        assertFalse(java.toLowerCase().contains("sushiboss"));
    }

    /** Light lockup has ~2400+ near-white opaque pixels; dark/transparent lockup has far fewer. */
    private static boolean hasAlphaNotFlatWhiteBackdrop(BufferedImage img) {
        int whiteOpaque = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                int a = (argb >> 24) & 0xff;
                int r = (argb >> 16) & 0xff;
                int g = (argb >> 8) & 0xff;
                int b = argb & 0xff;
                if (a > 200 && r > 240 && g > 240 && b > 240) {
                    whiteOpaque++;
                }
            }
        }
        return whiteOpaque < 800;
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
