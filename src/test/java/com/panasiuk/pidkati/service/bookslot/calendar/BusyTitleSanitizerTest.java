package com.panasiuk.pidkati.service.bookslot.calendar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BusyTitleSanitizerTest {

    @Test
    void sanitizerTruncatesAndStripsControls() {
        String longTitle = "a".repeat(250);
        assertEquals(200, BusyTitleSanitizer.sanitize(longTitle).length());
        assertEquals("Busy", BusyTitleSanitizer.sanitize("  \n\t  "));
        assertEquals("Lunch", BusyTitleSanitizer.sanitize("Lun\u0001ch"));
    }
}
