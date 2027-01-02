package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.service.bookslot.storage.BookslotObjectStorage;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.io.InputStream;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class BookslotPortfolioUploadServiceTest {

    @Test
    void storeFileReturnsPublicCdnUrl() {
        AtomicReference<String> storedKey = new AtomicReference<>();
        BookslotObjectStorage storage = new BookslotObjectStorage() {
            @Override
            public void put(String key, InputStream body, long size, String contentType) {
                storedKey.set(key);
            }

            @Override
            public Resource get(String key) {
                return new ByteArrayResource(new byte[0]);
            }

            @Override
            public String publicUrl(String key) {
                return "https://media.example.com/" + key;
            }
        };
        BookslotPortfolioUploadService service = new BookslotPortfolioUploadService(
                mock(BookslotAdminPortfolioService.class),
                mock(BookslotWorkspaceGuard.class),
                storage);

        MockMultipartFile file = new MockMultipartFile("file", "shot.jpg", "image/jpeg", new byte[]{1, 2, 3});
        String url = service.storeFile("ws_savitska", file);

        assertTrue(url.startsWith("https://media.example.com/ws_savitska/pf_"));
        assertTrue(url.endsWith(".jpg"));
        assertEquals(url.substring("https://media.example.com/".length()), storedKey.get());
    }
}
