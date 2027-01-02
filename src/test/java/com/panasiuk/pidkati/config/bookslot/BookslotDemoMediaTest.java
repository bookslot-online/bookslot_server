package com.panasiuk.pidkati.config.bookslot;

import com.panasiuk.pidkati.service.bookslot.storage.BookslotObjectStorage;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotDemoMediaTest {

    @Test
    void bundlesTheDemoHeroStillOnTheClasspath() {
        assertTrue(new ClassPathResource("bookslot-demo/pf_herostudio.webp").exists());
        assertTrue(new ClassPathResource("bookslot-demo/pf_svcfrench.svg").exists());
    }

    @Test
    void storesUnderTheWorkspaceAndUsesTheApiWhenThereIsNoCdn() {
        AtomicReference<String> key = new AtomicReference<>();
        BookslotObjectStorage storage = storage(key, null);
        String path = BookslotDemoMedia.store(
                storage,
                "ws_oksananails",
                "pf_herostudio.webp",
                "image/webp",
                new ByteArrayInputStream(new byte[] {1, 2}),
                2);
        assertEquals("ws_oksananails/pf_herostudio.webp", key.get());
        assertEquals("/api/v1/bookslot/public/portfolio-files/ws_oksananails/pf_herostudio.webp", path);
    }

    @Test
    void usesTheCdnUrlWhenStoragePublishesOne() {
        BookslotObjectStorage storage = storage(new AtomicReference<>(), "https://media.example.com");
        String path = BookslotDemoMedia.store(
                storage,
                "ws_oksananails",
                "pf_svcfrench.svg",
                "image/svg+xml",
                new ByteArrayInputStream(new byte[] {1}),
                1);
        assertEquals("https://media.example.com/ws_oksananails/pf_svcfrench.svg", path);
    }

    private static BookslotObjectStorage storage(AtomicReference<String> key, String publicBase) {
        return new BookslotObjectStorage() {
            @Override
            public void put(String storedKey, InputStream body, long size, String contentType) {
                key.set(storedKey);
            }

            @Override
            public Resource get(String storedKey) {
                return new ByteArrayResource(new byte[0]);
            }

            @Override
            public String publicUrl(String storedKey) {
                return publicBase == null ? null : publicBase + "/" + storedKey;
            }
        };
    }
}
