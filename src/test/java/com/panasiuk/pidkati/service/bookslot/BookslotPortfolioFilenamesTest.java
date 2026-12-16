package com.panasiuk.pidkati.service.bookslot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotPortfolioFilenamesTest {

    @Test
    void acceptsDemoHeroAndSvgKeys() {
        assertTrue(BookslotPortfolioFilenames.isPublicFilename("pf_herostudio.webp"));
        assertTrue(BookslotPortfolioFilenames.isPublicFilename("pf_svcfrench.svg"));
        assertTrue(BookslotPortfolioFilenames.isPublicFilename("pf_abc123.jpg"));
    }

    @Test
    void rejectsEscapesAndUnknownTypes() {
        assertFalse(BookslotPortfolioFilenames.isPublicFilename("../secret.jpg"));
        assertFalse(BookslotPortfolioFilenames.isPublicFilename("pf_hero.exe"));
        assertFalse(BookslotPortfolioFilenames.isPublicFilename("hero-studio.webp"));
    }
}
