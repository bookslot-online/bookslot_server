package com.panasiuk.pidkati.service.bookslot.storage;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class LocalDiskBookslotObjectStorage implements BookslotObjectStorage {

    private final Path root;

    public LocalDiskBookslotObjectStorage(String uploadDir) {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public void put(String key, InputStream body, long size, String contentType) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(body, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "upload_failed");
        }
    }

    @Override
    public Resource get(String key) {
        Path file = resolve(key);
        if (!Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "file_not_found");
        }
        return new FileSystemResource(file);
    }

    @Override
    public String publicUrl(String key) {
        return null;
    }

    private Path resolve(String key) {
        Path file = root.resolve(key).normalize();
        if (!file.startsWith(root)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_filename");
        }
        return file;
    }
}
