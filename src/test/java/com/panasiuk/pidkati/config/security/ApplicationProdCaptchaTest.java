package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationProdCaptchaTest {

    @Test
    void applicationProdYml_captchaEnabledDefaultsTrue() throws Exception {
        String yml = Files.readString(Path.of("src/main/resources/application-prod.yml"));
        assertTrue(yml.contains("enabled: ${CAPTCHA_ENABLED:true}"));
    }
}
