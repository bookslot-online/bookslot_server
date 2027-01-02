package com.panasiuk.pidkati.service.phone.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TwilioFromNumbersTest {

    @Test
    void restoresPlusWhenYamlStrippedIt() {
        assertEquals("+15403616684", TwilioFromNumbers.e164OrNull("15403616684"));
        assertEquals("+15403616684", TwilioFromNumbers.e164OrNull("+15403616684"));
        assertEquals("Bookslot", TwilioFromNumbers.e164OrNull("Bookslot"));
        assertNull(TwilioFromNumbers.e164OrNull(" "));
    }
}
