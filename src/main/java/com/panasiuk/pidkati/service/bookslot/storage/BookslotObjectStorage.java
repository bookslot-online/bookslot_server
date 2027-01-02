package com.panasiuk.pidkati.service.bookslot.storage;

import org.springframework.core.io.Resource;

import java.io.InputStream;

public interface BookslotObjectStorage {

    void put(String key, InputStream body, long size, String contentType);

    Resource get(String key);

    /** Absolute CDN URL, or null when the file is served through the API. */
    String publicUrl(String key);
}
