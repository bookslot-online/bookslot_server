package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ApplicationProdSecretsTest {

    private static final Pattern YAML_DEFAULT_SECRET123 =
        Pattern.compile(":secret123\\b");
    private static final Pattern YAML_DEFAULT_DEV_ONLY =
        Pattern.compile(":dev-only-change-me\\b");

    @Test
    void applicationProdYml_hasNoLabeledDevPasswordDefaults() throws Exception {
        String yml = Files.readString(Path.of("src/main/resources/application-prod.yml"));
        assertFalse(YAML_DEFAULT_SECRET123.matcher(yml).find(), "prod yml must not default passwords to secret123");
        assertFalse(YAML_DEFAULT_DEV_ONLY.matcher(yml).find(), "prod yml must not default secrets to dev-only-change-me");
        assertFalse(yml.contains("${ADMIN_PASSWORD:"));
        assertFalse(yml.contains("${JWT_SECRET:"));
    }
}
