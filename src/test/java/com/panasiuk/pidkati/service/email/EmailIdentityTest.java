package com.panasiuk.pidkati.service.email;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailIdentityTest {
    @Test
    void canonicalizeGmailDotsPlusAndGooglemail() {
        assertEquals("antiques1876@gmail.com",
            EmailIdentity.canonicalize("a.n.tiq.ue.s.18.76+bot@googlemail.com"));
        assertEquals("user@yahoo.com", EmailIdentity.canonicalize("User+tag@Yahoo.com"));
    }

    @Test
    void rejectSmsGatewayAndDisposable() {
        assertThrows(IllegalArgumentException.class,
            () -> EmailIdentity.assertSendable(EmailIdentity.canonicalize("8642487259@tmomail.net")));
        assertThrows(IllegalArgumentException.class,
            () -> EmailIdentity.assertSendable("x@mailinator.com"));
    }

    @Test
    void allowNormalMailbox() {
        EmailIdentity.assertSendable("savivaleriia27@gmail.com");
    }
}
