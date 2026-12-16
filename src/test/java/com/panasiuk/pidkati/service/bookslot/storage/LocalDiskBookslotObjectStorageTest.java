package com.panasiuk.pidkati.service.bookslot.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocalDiskBookslotObjectStorageTest {

    @TempDir
    Path dir;

    @Test
    void putOverwritesTheSameKeySoSeedCanRerun() throws Exception {
        LocalDiskBookslotObjectStorage storage = new LocalDiskBookslotObjectStorage(dir.toString());
        storage.put("ws/pf_herostudio.webp", new ByteArrayInputStream(new byte[] {1}), 1, "image/webp");
        storage.put("ws/pf_herostudio.webp", new ByteArrayInputStream(new byte[] {2, 3}), 2, "image/webp");
        assertEquals(2, Files.size(dir.resolve("ws/pf_herostudio.webp")));
    }
}
