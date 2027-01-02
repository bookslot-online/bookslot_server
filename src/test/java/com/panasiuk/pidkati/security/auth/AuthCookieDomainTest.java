package com.panasiuk.pidkati.security.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AuthCookieDomainTest {

    @Test
    void sharesParentDomainOnBookslotHosts() {
        assertEquals("bookslot.online", AuthCookieDomain.forHost("api.bookslot.online"));
        assertEquals("bookslot.online", AuthCookieDomain.forHost("bookslot.online"));
        assertEquals("bookslot.online", AuthCookieDomain.forHost("www.bookslot.online"));
    }

    @Test
    void leavesLocalAndUnknownHostsHostOnly() {
        assertNull(AuthCookieDomain.forHost("localhost"));
        assertNull(AuthCookieDomain.forHost("127.0.0.1"));
        assertNull(AuthCookieDomain.forHost(null));
        assertNull(AuthCookieDomain.forHost(""));
    }
}
