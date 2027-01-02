package com.panasiuk.pidkati.model.bookslot;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotWorkspaceTest {

    @Test
    void heroTaglineIsEnabled_newWorkspaceWithoutSloganIsOff() {
        assertFalse(new BookslotWorkspace().heroTaglineIsEnabled());
    }

    @Test
    void heroTaglineIsEnabled_legacyNullStaysOnWhenSloganExists() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setTaglineByLocale(Map.of("cs", "Klíd"));
        assertTrue(workspace.heroTaglineIsEnabled());
    }

    @Test
    void heroTaglineIsEnabled_blankLegacySloganIsOff() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setTaglineByLocale(Map.of("cs", "   "));
        assertFalse(workspace.heroTaglineIsEnabled());
    }

    @Test
    void heroTaglineIsEnabled_explicitOnWithoutText() {
        assertTrue(new BookslotWorkspace().setHeroTaglineEnabled(true).heroTaglineIsEnabled());
    }

    @Test
    void heroTaglineIsEnabled_explicitOffHidesExistingSlogan() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setHeroTaglineEnabled(false)
                .setTaglineByLocale(Map.of("cs", "Klíd"));
        assertFalse(workspace.heroTaglineIsEnabled());
    }
}
