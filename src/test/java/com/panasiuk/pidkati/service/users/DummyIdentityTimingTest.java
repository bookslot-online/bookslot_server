package com.panasiuk.pidkati.service.users;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DummyIdentityTimingTest {

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void padUnknownIdentity_callsMatchesOnStubHash() {
        DummyIdentityTiming.padUnknownIdentity(passwordEncoder, "any-secret");

        verify(passwordEncoder).matches("any-secret", DummyIdentityTiming.BCRYPT_TIMING_STUB);
    }
}
