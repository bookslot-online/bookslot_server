package com.panasiuk.pidkati.model.bookslot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BookslotWorkspaceSettingsTest {

    @Test
    void resolveLeadDays_defaultsAndClamps() {
        assertEquals(14, BookslotWorkspaceSettings.resolveLeadDays(null));
        assertEquals(0, BookslotWorkspaceSettings.resolveLeadDays(-3));
        assertEquals(56, BookslotWorkspaceSettings.resolveLeadDays(90));
        assertEquals(21, BookslotWorkspaceSettings.resolveLeadDays(21));
    }
}
