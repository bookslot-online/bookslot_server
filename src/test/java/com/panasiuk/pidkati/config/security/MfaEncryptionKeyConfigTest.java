package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MfaEncryptionKeyConfigTest {

    @Test
    void applicationProdYml_requiresEncryptionKeyWithoutDefault() throws IOException {
        String yaml = Files.readString(Path.of("src/main/resources/application-prod.yml"));
        assertTrue(
            yaml.contains("encryption-key: ${MFA_TOKEN_ENCRYPTION_KEY}"),
            "prod must bind app.mfa.encryption-key from MFA_TOKEN_ENCRYPTION_KEY"
        );
        assertFalse(
            Pattern.compile("MFA_TOKEN_ENCRYPTION_KEY:[^}\\s]").matcher(yaml).find(),
            "prod must not default MFA_TOKEN_ENCRYPTION_KEY"
        );
    }
}
