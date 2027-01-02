package com.panasiuk.pidkati.service.bookslot;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookslotPortfolioMediaLimitsTest {

    @Test
    void rejectsOversizedImage() {
        byte[] payload = new byte[(int) BookslotPortfolioMediaLimits.IMAGE_MAX_BYTES + 1];
        MockMultipartFile file = new MockMultipartFile("file", "x.jpg", "image/jpeg", payload);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> BookslotPortfolioMediaLimits.assertWithinLimit(file, "image/jpeg"));

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, ex.getStatusCode());
    }

    @Test
    void rejectsOversizedVideo() {
        byte[] payload = new byte[(int) BookslotPortfolioMediaLimits.VIDEO_MAX_BYTES + 1];
        MockMultipartFile file = new MockMultipartFile("file", "x.mp4", "video/mp4", payload);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> BookslotPortfolioMediaLimits.assertWithinLimit(file, "video/mp4"));

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, ex.getStatusCode());
    }

    @Test
    void allowsImageAtCap() {
        byte[] payload = new byte[(int) BookslotPortfolioMediaLimits.IMAGE_MAX_BYTES];
        MockMultipartFile file = new MockMultipartFile("file", "x.jpg", "image/jpeg", payload);

        assertDoesNotThrow(() -> BookslotPortfolioMediaLimits.assertWithinLimit(file, "image/jpeg"));
    }
}