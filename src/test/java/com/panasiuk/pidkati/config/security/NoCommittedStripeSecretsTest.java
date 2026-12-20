package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards HEAD docs and main sources against committed Stripe test secrets.
 * Failure messages report path, line number, and pattern name only — never the matching value.
 */
class NoCommittedStripeSecretsTest {

    private static final Path REPO_ROOT = Path.of(".").toAbsolutePath().normalize();
    private static final Path STRIPE_SETUP = Path.of("STRIPE_SETUP.md");

    private static final Pattern SK_TEST_SECRET = Pattern.compile("sk_test_[0-9A-Za-z]{10,}");
    private static final Pattern WHSEC_HEX = Pattern.compile("whsec_[0-9a-f]{20,}");

    private static final Set<String> ALLOWED_SK_TEST = Set.of(
            "sk_test_PLACEHOLDER"
    );
    private static final Set<String> ALLOWED_WHSEC = Set.of(
            "whsec_PLACEHOLDER"
    );

    @Test
    void srcMainAndStripeSetup_doNotCommitStripeTestSecrets() throws IOException {
        List<String> hits = new ArrayList<>();
        scanFile(STRIPE_SETUP, hits);
        try (Stream<Path> walk = Files.walk(Path.of("src/main"))) {
            walk.filter(Files::isRegularFile)
                    .filter(NoCommittedStripeSecretsTest::isTextSource)
                    .forEach(path -> {
                        try {
                            scanFile(path, hits);
                        } catch (IOException e) {
                            throw new IllegalStateException("Failed to read " + relative(path), e);
                        }
                    });
        }
        assertTrue(hits.isEmpty(), () -> String.join(System.lineSeparator(), hits));
    }

    private static boolean isTextSource(Path path) {
        String name = path.getFileName().toString().toLowerCase();
        return name.endsWith(".java")
                || name.endsWith(".yml")
                || name.endsWith(".yaml")
                || name.endsWith(".md")
                || name.endsWith(".properties")
                || name.endsWith(".xml")
                || name.endsWith(".json")
                || name.endsWith(".txt")
                || name.endsWith(".sql")
                || name.endsWith(".html")
                || name.endsWith(".js")
                || name.endsWith(".css")
                || name.startsWith(".env");
    }

    private static void scanFile(Path path, List<String> hits) throws IOException {
        List<String> lines = Files.readAllLines(path);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            scanPattern(path, i + 1, line, SK_TEST_SECRET, ALLOWED_SK_TEST, "sk_test_[0-9A-Za-z]{10,}", hits);
            scanPattern(path, i + 1, line, WHSEC_HEX, ALLOWED_WHSEC, "whsec_[0-9a-f]{20,}", hits);
        }
    }

    private static void scanPattern(
            Path path,
            int lineNumber,
            String line,
            Pattern pattern,
            Set<String> allowed,
            String patternName,
            List<String> hits
    ) {
        var matcher = pattern.matcher(line);
        while (matcher.find()) {
            String token = matcher.group();
            if (allowed.contains(token) || isDocumentedEllipsis(token)) {
                continue;
            }
            hits.add(relative(path) + ":" + lineNumber + " matches " + patternName);
        }
    }

    /** Documented truncated examples such as sk_test_... / whsec_... */
    private static boolean isDocumentedEllipsis(String token) {
        return token.contains("...") || token.endsWith("_");
    }

    private static String relative(Path path) {
        Path abs = path.toAbsolutePath().normalize();
        if (abs.startsWith(REPO_ROOT)) {
            return REPO_ROOT.relativize(abs).toString();
        }
        return path.toString();
    }
}
