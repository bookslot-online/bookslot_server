package com.panasiuk.pidkati.service.bookslot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BookslotPortfolioMediaTypesTest {

    @Test
    void usesFilenameWhenBrowserSendsOctetStreamMp4() {
        assertEquals("video/mp4", BookslotPortfolioMediaTypes.resolve("application/octet-stream", "clip.MP4"));
    }

    @Test
    void usesFilenameWhenContentTypeMissingForMov() {
        assertEquals("video/quicktime", BookslotPortfolioMediaTypes.resolve("", "IMG_1234.MOV"));
    }

    @Test
    void stripsCodecsParameterOnVideoMp4() {
        assertEquals("video/mp4", BookslotPortfolioMediaTypes.resolve("video/mp4; codecs=\"avc1.42E01E\"", "clip.mp4"));
    }
}
