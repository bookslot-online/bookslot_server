package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.security.MfaChallengeService;
import com.panasiuk.pidkati.service.users.AccountDeletionService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import com.panasiuk.pidkati.service.users.LoginAttemptThrottleService;
import com.panasiuk.pidkati.service.users.UserEmailLookup;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import com.panasiuk.pidkati.service.users.oauth.OAuthProvider;
import com.panasiuk.pidkati.service.users.oauth.OAuthUserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class OAuthLoginServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthSessionService authSessionService;

    @Mock
    private MfaChallengeService mfaChallengeService;

    @Mock
    private LoginAttemptThrottleService loginAttemptThrottleService;

    @Mock
    private AccountDeletionService accountDeletionService;

    @Mock
    private AvailabilityCheckCache availabilityCheckCache;

    private OAuthLoginServiceImpl oAuthLoginService;

    @BeforeEach
    void setUp() {
        oAuthLoginService = new OAuthLoginServiceImpl(
            userRepository,
            new UserEmailLookup(userRepository),
            passwordEncoder,
            authSessionService,
            mfaChallengeService,
            loginAttemptThrottleService,
            accountDeletionService,
            availabilityCheckCache
        );
    }

    @Test
    void createsUserWhenMissing() {
        OAuthUserInfo userInfo = new OAuthUserInfo()
            .setProvider(OAuthProvider.GOOGLE)
            .setSubject("sub-123")
            .setEmail("john.doe@example.com")
            .setFirstName("John")
            .setLastName("Doe");
        HttpServletRequest request = mock(HttpServletRequest.class);

        when(userRepository.findByEmail("john.doe@example.com")).thenReturn(Optional.empty());
        when(userRepository.findById("john.doe")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthSessionContext context = new AuthSessionContext().setDeviceId("device123");
        AuthResponseDTO response = new AuthResponseDTO().setAccessToken(null).setUser(new com.panasiuk.pidkati.dto.users.SanitizedUserDTO().setLogin("john.doe"));
        when(authSessionService.resolveContext(request)).thenReturn(context);
        when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(HttpServletResponse.class))).thenReturn(response);

        Object result = oAuthLoginService.login(userInfo, request);
        assertTrue(result instanceof AuthResponseDTO);
        assertNull(((AuthResponseDTO) result).getAccessToken());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertEquals("john.doe", userCaptor.getValue().getLogin());
        assertEquals("john.doe@example.com", userCaptor.getValue().getEmail());
        assertFalse(UserPasswordCredentials.isEnabled(userCaptor.getValue()));
    }

    @Test
    void reusesExistingUser() {
        OAuthUserInfo userInfo = new OAuthUserInfo()
            .setProvider(OAuthProvider.APPLE)
            .setSubject("apple-sub")
            .setEmail("existing@example.com");
        HttpServletRequest request = mock(HttpServletRequest.class);

        User existing = new User();
        existing.setLogin("existing");
        existing.setEmail("existing@example.com");
        existing.setActive(true);

        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(existing));
        when(userRepository.save(existing)).thenReturn(existing);
        AuthSessionContext context = new AuthSessionContext().setDeviceId("device123");
        AuthResponseDTO response = new AuthResponseDTO().setAccessToken(null).setUser(new com.panasiuk.pidkati.dto.users.SanitizedUserDTO().setLogin("existing"));
        when(authSessionService.resolveContext(request)).thenReturn(context);
        when(authSessionService.createSession(eq(existing), eq(context), any(), nullable(HttpServletResponse.class))).thenReturn(response);

        Object result = oAuthLoginService.login(userInfo, request);
        assertTrue(result instanceof AuthResponseDTO);
        assertNull(((AuthResponseDTO) result).getAccessToken());
        verify(userRepository).save(existing);
    }

    @Test
    void appendsSuffixWhenLoginTaken() {
        OAuthUserInfo userInfo = new OAuthUserInfo()
            .setProvider(OAuthProvider.GOOGLE)
            .setSubject("sub-456")
            .setEmail("user@example.com");
        HttpServletRequest request = mock(HttpServletRequest.class);

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.empty());
        when(userRepository.findById("user")).thenReturn(Optional.of(new User()));
        when(userRepository.findById("user-1")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthSessionContext context = new AuthSessionContext().setDeviceId("device123");
        AuthResponseDTO response = new AuthResponseDTO().setAccessToken(null).setUser(new com.panasiuk.pidkati.dto.users.SanitizedUserDTO().setLogin("john.doe"));
        when(authSessionService.resolveContext(request)).thenReturn(context);
        when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(HttpServletResponse.class))).thenReturn(response);

        Object result = oAuthLoginService.login(userInfo, request);
        assertTrue(result instanceof AuthResponseDTO);
        assertNull(((AuthResponseDTO) result).getAccessToken());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertEquals("user-1", userCaptor.getValue().getLogin());
    }
}
