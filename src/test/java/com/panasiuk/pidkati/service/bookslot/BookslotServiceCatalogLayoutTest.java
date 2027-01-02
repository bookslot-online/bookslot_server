package com.panasiuk.pidkati.service.bookslot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotServiceCatalogLayoutTest {

    @Test
    void enabledDefaultsToOn() {
        assertTrue(BookslotServiceCatalogLayout.isEnabled(null));
        assertTrue(BookslotServiceCatalogLayout.isEnabled(true));
        assertFalse(BookslotServiceCatalogLayout.isEnabled(false));
    }

    @Test
    void minCountIsClamped() {
        assertEquals(4, BookslotServiceCatalogLayout.sanitizeMinCount(null));
        assertEquals(2, BookslotServiceCatalogLayout.sanitizeMinCount(1));
        assertEquals(99, BookslotServiceCatalogLayout.sanitizeMinCount(120));
        assertEquals(7, BookslotServiceCatalogLayout.sanitizeMinCount(7));
    }

    @Test
    void detailSizeDefaultsToStandard() {
        assertEquals("standard", BookslotServiceCatalogLayout.sanitizeDetailSize(null));
        assertEquals("compact", BookslotServiceCatalogLayout.sanitizeDetailSize("compact"));
        assertEquals("spacious", BookslotServiceCatalogLayout.sanitizeDetailSize("l"));
        assertEquals("standard", BookslotServiceCatalogLayout.sanitizeDetailSize("weird"));
    }
}