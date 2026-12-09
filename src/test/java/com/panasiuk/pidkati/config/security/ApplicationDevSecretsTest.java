package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationDevSecretsTest {

    @Test
    void applicationDevYml_doesNotEmbedLiveSecrets() throws Exception {
        String yml = Files.readString(Path.of("src/main/resources/application-dev.yml"));
        assertFalse(yml.contains("sk-proj-"));
        assertFalse(yml.contains("sk-"));
        assertTrue(yml.contains("${OPENAI_API_KEY"));
        assertTrue(yml.contains("${SMTP_PASSWORD"));
        assertTrue(yml.contains("${USER_ANON_SECRET"));
    }
}
