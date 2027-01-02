package com.panasiuk.pidkati.service.bookslot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BookslotHeroTextStyleTest {

    @Test
    void sanitizeMode_keepsClearAndGlass() {
        assertEquals("glass", BookslotHeroTextStyle.sanitizeMode("glass"));
        assertEquals("clear", BookslotHeroTextStyle.sanitizeMode("clear"));
        assertEquals("nothing", BookslotHeroTextStyle.sanitizeMode("nothing"));
        assertEquals("plaque", BookslotHeroTextStyle.sanitizeMode("plaque"));
        assertEquals("glass", BookslotHeroTextStyle.sanitizeMode("auto"));
        assertEquals("glass", BookslotHeroTextStyle.sanitizeMode("neon"));
    }

    @Test
    void sanitizeCopyPercent_defaultsAndClamps() {
        assertEquals(8.0, BookslotHeroTextStyle.sanitizeCopyPercent(null, BookslotHeroTextStyle.DEFAULT_COPY_X));
        assertEquals(82.0, BookslotHeroTextStyle.sanitizeCopyPercent(null, BookslotHeroTextStyle.DEFAULT_COPY_Y));
        assertEquals(8.0, BookslotHeroTextStyle.sanitizeCopyPercent(Double.NaN, 8.0));
        assertEquals(8.0, BookslotHeroTextStyle.sanitizeCopyPercent(Double.POSITIVE_INFINITY, 8.0));
        assertEquals(0.0, BookslotHeroTextStyle.sanitizeCopyPercent(-4.0, 8.0));
        assertEquals(100.0, BookslotHeroTextStyle.sanitizeCopyPercent(140.0, 8.0));
        assertEquals(33.5, BookslotHeroTextStyle.sanitizeCopyPercent(33.5, 8.0));
    }
}
