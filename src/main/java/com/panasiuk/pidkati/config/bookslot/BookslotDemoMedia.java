package com.panasiuk.pidkati.config.bookslot;

import com.panasiuk.pidkati.service.bookslot.storage.BookslotObjectStorage;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;

/** Puts bundled Velvet Nails demo stills into object storage (local disk or R2). */
public final class BookslotDemoMedia {

    private BookslotDemoMedia() {}

    public static String store(
            BookslotObjectStorage storage,
            String workspaceId,
            String filename,
            String contentType,
            InputStream body,
            long size) {
        String key = workspaceId + "/" + filename;
        storage.put(key, body, size, contentType);
        String publicUrl = storage.publicUrl(key);
        if (publicUrl != null && !publicUrl.isBlank()) {
            return publicUrl;
        }
        return "/api/v1/bookslot/public/portfolio-files/" + key;
    }

    public static String storeClasspath(
            BookslotObjectStorage storage,
            String workspaceId,
            String filename,
            String contentType) {
        ClassPathResource resource = new ClassPathResource("bookslot-demo/" + filename);
        try {
            long size = resource.contentLength();
            try (InputStream body = resource.getInputStream()) {
                return store(storage, workspaceId, filename, contentType, body, size);
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "demo_media_missing");
        }
    }
}
