package com.panasiuk.pidkati.service.phone.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.service.phone.TwilioVerifyMessageTexts;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TwilioVerifySmsSenderTest {

    private final TwilioVerifySmsSender sender = new TwilioVerifySmsSender(
        null,
        null,
        null,
        null,
        new ObjectMapper()
    );

    @Test
    void isApprovedStatusTrueWhenApproved() {
        assertTrue(sender.isApprovedStatus("{\"status\":\"approved\",\"valid\":true}"));
    }

    @Test
    void isApprovedStatusFalseWhenPending() {
        assertFalse(sender.isApprovedStatus("{\"status\":\"pending\"}"));
    }

    @Test
    void mapVerifyLocaleStripsRegion() {
        assertEquals("uk", TwilioVerifyMessageTexts.resolveVerifyLocaleKey("uk-UA"));
        assertEquals("cs", TwilioVerifyMessageTexts.resolveVerifyLocaleKey("cs-CZ"));
    }

    @Test
    void toTwilioTemplateTextUsesDoubleBraces() {
        assertEquals(
            "Ваш SushiBoss код підтвердження: {{code}}",
            TwilioVerifyMessageTexts.toTwilioTemplateText("Ваш SushiBoss код підтвердження: {code}")
        );
    }
}
