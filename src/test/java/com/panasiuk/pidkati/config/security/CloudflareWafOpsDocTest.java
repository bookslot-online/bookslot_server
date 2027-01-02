package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudflareWafOpsDocTest {

    @Test
    void cloudflareWafOpsDoc_existsAndDocumentsTrustHeaderEnv() throws Exception {
        Path path = Path.of("docs/cloudflare-waf-ops.md");
        assertTrue(Files.isRegularFile(path), "docs/cloudflare-waf-ops.md must exist");
        String body = Files.readString(path);
        assertTrue(body.contains("APP_CLIENT_IP_TRUST_CLOUDFLARE_HEADERS"));
    }
}
