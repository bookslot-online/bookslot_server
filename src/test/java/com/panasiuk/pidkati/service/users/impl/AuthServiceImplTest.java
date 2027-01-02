package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.common.utils.SubscriptionCodeRetriever;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.LoginRequestDTO;
import com.panasiuk.pidkati.dto.users.RegisterRequestDTO;
import com.panasiuk.pidkati.dto.users.SessionLimitResponseDTO;
import com.panasiuk.pidkati.dto.users.SanitizedUserDTO;
import com.panasiuk.pidkati.model.security.MfaMethod;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.ActiveSession;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.phone.PhoneVerificationPurpose;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import com.panasiuk.pidkati.service.email.EmailVerificationService;
import com.panasiuk.pidkati.service.phone.PhoneVerificationService;
import com.panasiuk.pidkati.config.security.CaptchaProperties;
import com.panasiuk.pidkati.exception.CaptchaRequiredException;
import com.panasiuk.pidkati.service.security.MfaChallengeService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import com.panasiuk.pidkati.service.users.DummyIdentityTiming;
import com.panasiuk.pidkati.service.users.LoginAttemptThrottleService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.*;

@SpringBootTest
@SuppressWarnings("null")
class AuthServiceImplTest {

    @Autowired
    private AuthServiceImpl authService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private AuthSessionService authSessionService;

    @MockitoBean
    private ActiveSessionService sessionService;

    @MockitoBean
    private SubscriptionCodeRetriever subscriptionCodeRetriever;

    @MockitoBean
    private MfaChallengeService mfaChallengeService;

    @MockitoBean
    private LoginAttemptThrottleService loginAttemptThrottleService;

    @MockitoBean
    private PhoneVerificationService phoneVerificationService;

    @MockitoBean
    private EmailVerificationService emailVerificationService;

    @MockitoBean
    private PhoneNumberNormalizer phoneNumberNormalizer;

    @MockitoBean
    private DeviceUtils deviceUtils;

    @Autowired
    private AvailabilityCheckCache availabilityCheckCache;

    @Autowired
    private CaptchaProperties captchaProperties;

    private static final String VERIFIED_PHONE = "+420720510590";
    private static final String PHONE_TOKEN = "phone-token-123";
    private static final String EMAIL_TOKEN = "email-token-123";
    private static final String VALID_PASSWORD = "Password1!";

    private void stubVerifiedPhone() {
        when(phoneNumberNormalizer.normalize(VERIFIED_PHONE)).thenReturn(VERIFIED_PHONE);
        doNothing().when(emailVerificationService).consumeToken(
            EMAIL_TOKEN,
            "new@example.com",
            EmailVerificationPurpose.REGISTER,
            null
        );
        doNothing().when(phoneVerificationService).consumeToken(
            PHONE_TOKEN,
            VERIFIED_PHONE,
            PhoneVerificationPurpose.REGISTER,
            null
        );
    }

    private RegisterRequestDTO baseRegisterRequest() {
        return new RegisterRequestDTO()
            .setLogin("newuser")
            .setEmail("new@example.com")
            .setPassword(VALID_PASSWORD)
            .setFirstName("John")
            .setLastName("Doe")
            .setPhone(VERIFIED_PHONE)
            .setEmailVerificationToken(EMAIL_TOKEN)
            .setPhoneVerificationToken(PHONE_TOKEN)
            .setTermsAcceptedAt(Instant.parse("2026-12-09T12:00:00Z"));
    }

    @BeforeEach
    void clearMockInvocations() {
        availabilityCheckCache.clear();
        lenient().when(deviceUtils.getClientIpAddress(any())).thenReturn("198.51.100.7");
        clearInvocations(
            userRepository,
            passwordEncoder,
            authSessionService,
            phoneVerificationService,
            emailVerificationService,
            phoneNumberNormalizer
        );
    }

    @Test
    void checkAvailability_doesNotQueryUserRepositoryForEmail() {
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);
        availabilityCheckCache.putEmail("taken@example.com", false);

        Map<String, Boolean> result = authService.checkAvailability(null, "taken@example.com", null, null);

        assertTrue(result.get("emailAvailable"));
        assertTrue(result.get("loginAvailable"));
        assertTrue(result.get("phoneAvailable"));
        verify(userRepository, never()).existsByEmail(any());
        verify(userRepository, never()).findByEmail(any());
        verify(userRepository, never()).findById(any());
        verify(userRepository, never()).findByPhone(any());
    }

    @TestFactory
    Stream<DynamicTest> testCheckAvailability() {
        return Stream.of(
            dynamicTest("return true for available login and email", () -> {
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                
                Map<String, Boolean> result = authService.checkAvailability("newuser", "new@example.com", null, null);
                assertTrue(result.get("loginAvailable"));
                assertTrue(result.get("emailAvailable"));
            }),
            dynamicTest("return true for taken login without looking it up", () -> {
                User existingUser = new User();
                when(userRepository.findById("existinguser")).thenReturn(Optional.of(existingUser));
                
                Map<String, Boolean> result = authService.checkAvailability("existinguser", "new@example.com", null, null);
                assertTrue(result.get("loginAvailable"));
                assertTrue(result.get("emailAvailable"));
                verify(userRepository, never()).findById(any());
            }),
            dynamicTest("return true for taken email without looking it up", () -> {
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                when(userRepository.existsByEmail("existing@example.com")).thenReturn(true);
                
                Map<String, Boolean> result = authService.checkAvailability("newuser", "existing@example.com", null, null);
                assertTrue(result.get("loginAvailable"));
                assertTrue(result.get("emailAvailable"));
                verify(userRepository, never()).existsByEmail(any());
            }),
            dynamicTest("handle null login", () -> {
                Map<String, Boolean> result = authService.checkAvailability(null, "new@example.com", null, null);
                assertTrue(result.get("loginAvailable"));
                assertTrue(result.get("emailAvailable"));
            }),
            dynamicTest("handle null email", () -> {
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                
                Map<String, Boolean> result = authService.checkAvailability("newuser", null, null, null);
                assertTrue(result.get("loginAvailable"));
                assertTrue(result.get("emailAvailable"));
            }),
            dynamicTest("trim login and email", () -> {
                Map<String, Boolean> result = authService.checkAvailability("  newuser  ", "  new@example.com  ", null, null);
                assertTrue(result.get("loginAvailable"));
                assertTrue(result.get("emailAvailable"));
                verify(userRepository, never()).findById(any());
                verify(userRepository, never()).existsByEmail(any());
            }),
            dynamicTest("handle blank login", () -> {
                Map<String, Boolean> result = authService.checkAvailability("   ", "new@example.com", null, null);
                assertTrue(result.get("loginAvailable"));
                assertTrue(result.get("emailAvailable"));
            }),
            dynamicTest("handle blank email", () -> {
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                
                Map<String, Boolean> result = authService.checkAvailability("newuser", "   ", null, null);
                assertTrue(result.get("loginAvailable"));
                assertTrue(result.get("emailAvailable"));
            }),
            dynamicTest("return true when phone is taken without looking it up", () -> {
                when(phoneNumberNormalizer.normalize("+420731484878")).thenReturn("+420731484878");
                when(userRepository.findByPhone("+420731484878")).thenReturn(Optional.of(new User().setLogin("other")));

                Map<String, Boolean> result = authService.checkAvailability(null, null, "+420731484878", null);
                assertTrue(result.get("phoneAvailable"));
                verify(userRepository, never()).findByPhone(any());
                verify(phoneNumberNormalizer, never()).normalize(any());
            }),
            dynamicTest("return true when phone belongs to excluded login without lookup", () -> {
                when(phoneNumberNormalizer.normalize("+420731484878")).thenReturn("+420731484878");
                when(userRepository.findByPhone("+420731484878"))
                        .thenReturn(Optional.of(new User().setLogin("current-user")));

                Map<String, Boolean> result =
                        authService.checkAvailability(null, null, "+420731484878", "current-user");
                assertTrue(result.get("phoneAvailable"));
                verify(userRepository, never()).findByPhone(any());
            }),
            dynamicTest("does not query phone availability cache or repository", () -> {
                availabilityCheckCache.clear();
                clearInvocations(userRepository);
                when(phoneNumberNormalizer.normalize("+420731484878")).thenReturn("+420731484878");
                when(userRepository.findByPhone("+420731484878")).thenReturn(Optional.empty());

                authService.checkAvailability(null, null, "+420731484878", null);
                authService.checkAvailability(null, null, "+420731484878", null);

                verify(userRepository, never()).findByPhone(any());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testRegister() {
        return Stream.of(
            dynamicTest("register_withoutTermsAcceptedAt_returnsTermsRequired", () -> {
                RegisterRequestDTO req = baseRegisterRequest().setTermsAcceptedAt(null);
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                when(userRepository.existsByEmail("new@example.com")).thenReturn(false);

                AuthResponseDTO response = authService.register(req, request);

                assertEquals("TERMS_REQUIRED", response.getError());
                assertNull(response.getAccessToken());
                assertNull(response.getUser());
                verify(userRepository, never()).save(any());
            }),
            dynamicTest("register new user successfully", () -> {
                RegisterRequestDTO req = baseRegisterRequest()
                        .setLocale("en-US")
                        .setZoneId("America/New_York");
                stubVerifiedPhone();
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
                when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("encodedPassword");
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                
                User savedUser = new User();
                savedUser.setLogin("newuser");
                savedUser.setEmail("new@example.com");
                when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    assertTrue(user.getRoles().contains("USER"));
                    assertFalse(user.getRoles().contains("SALON_OWNER"));
                    assertEquals(req.getTermsAcceptedAt(), user.getTermsAcceptedAt());
                    return savedUser;
                });
                
                AuthResponseDTO response = authService.register(req, request);
                
                assertNotNull(response);
                assertNull(response.getError());
                assertNull(response.getAccessToken());
                assertNotNull(response.getUser());
                verify(userRepository).save(any(User.class));
                verify(authSessionService).createSession(any(User.class), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class));
                verify(emailVerificationService, never()).consumeToken(any(), any(), any(), any());
                verify(phoneVerificationService, never()).consumeToken(any(), any(), any(), any());
            }),
            dynamicTest("return LOGIN_TAKEN error when login exists", () -> {
                RegisterRequestDTO req = new RegisterRequestDTO()
                        .setLogin("existinguser")
                        .setEmail("new@example.com")
                        .setPassword(VALID_PASSWORD)
                        .setFirstName("John")
                        .setLastName("Doe");
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                User existingUser = new User();
                when(userRepository.findById("existinguser")).thenReturn(Optional.of(existingUser));
                
                AuthResponseDTO response = authService.register(req, request);
                
                assertEquals("LOGIN_TAKEN", response.getError());
                assertNull(response.getAccessToken());
                assertNull(response.getUser());
            }),
            dynamicTest("return REGISTRATION_REJECTED when email exists", () -> {
                RegisterRequestDTO req = new RegisterRequestDTO()
                        .setLogin("newuser")
                        .setEmail("existing@example.com")
                        .setPassword(VALID_PASSWORD)
                        .setFirstName("John")
                        .setLastName("Doe");
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                when(userRepository.findByCanonicalEmail("existing@example.com"))
                        .thenReturn(Optional.of(new User()));
                clearInvocations(userRepository);
                
                AuthResponseDTO response = authService.register(req, request);
                
                assertEquals("REGISTRATION_REJECTED", response.getError());
                assertNull(response.getAccessToken());
                assertNull(response.getUser());
                verify(userRepository, never()).save(any());
            }),
            dynamicTest("use default locale when not provided", () -> {
                RegisterRequestDTO req = baseRegisterRequest()
                        .setLocale(null)
                        .setZoneId(null);
                stubVerifiedPhone();
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
                when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("encodedPassword");
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                
                User savedUser = new User();
                when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    assertEquals("uk-UA", user.getLocale());
                    assertEquals("Europe/Kyiv", user.getZoneId());
                    return savedUser;
                });
                
                authService.register(req, request);
            }),
            dynamicTest("throw exception for null request", () -> {
                RegisterRequestDTO req = new RegisterRequestDTO()
                        .setLogin("newuser")
                        .setEmail("new@example.com")
                        .setPassword(VALID_PASSWORD)
                        .setFirstName("John")
                        .setLastName("Doe");

                assertThrows(jakarta.validation.ConstraintViolationException.class, () -> {
                    authService.register(req, null);
                });
            }),
            dynamicTest("throw exception for null register request", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);

                assertThrows(jakarta.validation.ConstraintViolationException.class, () -> {
                    authService.register(null, request);
                });
            }),
            dynamicTest("register without verification tokens when not required", () -> {
                RegisterRequestDTO req = new RegisterRequestDTO()
                        .setLogin("newuser")
                        .setEmail("new@example.com")
                        .setPassword(VALID_PASSWORD)
                        .setFirstName("John")
                        .setLastName("Doe")
                        .setPhone(VERIFIED_PHONE)
                        .setTermsAcceptedAt(Instant.parse("2026-12-09T12:00:00Z"));
                when(phoneNumberNormalizer.normalize(VERIFIED_PHONE)).thenReturn(VERIFIED_PHONE);

                HttpServletRequest request = mock(HttpServletRequest.class);
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
                when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("encodedPassword");
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

                AuthResponseDTO response = authService.register(req, request);

                assertNull(response.getError());
                assertNull(response.getAccessToken());
            }),
            dynamicTest("register without phone when verification is not required", () -> {
                ReflectionTestUtils.setField(authService, "registerVerificationRequired", false);
                RegisterRequestDTO req = baseRegisterRequest().setPhone(null);
                clearInvocations(phoneNumberNormalizer, phoneVerificationService, emailVerificationService, userRepository);

                HttpServletRequest request = mock(HttpServletRequest.class);
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
                when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("encodedPassword");
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    assertNull(user.getPhone());
                    return user;
                });

                AuthResponseDTO response = authService.register(req, request);

                assertNull(response.getError());
                assertNull(response.getAccessToken());
                verify(userRepository).save(any(User.class));
                verify(phoneNumberNormalizer, never()).normalize(any());
                verify(phoneVerificationService, never()).consumeToken(any(), any(), any(), any());
                verify(emailVerificationService, never()).consumeToken(any(), any(), any(), any());
            }),
            dynamicTest("register with email verification only when phone blank and verification required", () -> {
                ReflectionTestUtils.setField(authService, "registerVerificationRequired", true);
                try {
                    RegisterRequestDTO req = baseRegisterRequest()
                            .setPhone(null)
                            .setPhoneVerificationToken(null);
                    clearInvocations(phoneNumberNormalizer, phoneVerificationService, emailVerificationService, userRepository);
                    stubVerifiedPhone();
                    HttpServletRequest request = mock(HttpServletRequest.class);
                    when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                    when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                    when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
                    when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("encodedPassword");
                    AuthSessionContext context = buildContext();
                    when(authSessionService.resolveContext(request)).thenReturn(context);
                    when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                    when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
                        User user = invocation.getArgument(0);
                        assertNull(user.getPhone());
                        return user;
                    });

                    AuthResponseDTO response = authService.register(req, request);

                    assertNull(response.getError());
                    assertNull(response.getAccessToken());
                    verify(emailVerificationService).consumeToken(
                            EMAIL_TOKEN,
                            "new@example.com",
                            EmailVerificationPurpose.REGISTER,
                            null
                    );
                    verify(phoneVerificationService, never()).consumeToken(any(), any(), any(), any());
                } finally {
                    ReflectionTestUtils.setField(authService, "registerVerificationRequired", false);
                }
            }),
            dynamicTest("return EMAIL_VERIFICATION_REQUIRED when token missing and verification required", () -> {
                ReflectionTestUtils.setField(authService, "registerVerificationRequired", true);
                try {
                    RegisterRequestDTO req = baseRegisterRequest()
                            .setPhone(null)
                            .setEmailVerificationToken("   ");
                    clearInvocations(userRepository);
                    HttpServletRequest request = mock(HttpServletRequest.class);
                    when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                    when(userRepository.existsByEmail("new@example.com")).thenReturn(false);

                    AuthResponseDTO response = authService.register(req, request);

                    assertEquals("EMAIL_VERIFICATION_REQUIRED", response.getError());
                    verify(userRepository, never()).save(any());
                } finally {
                    ReflectionTestUtils.setField(authService, "registerVerificationRequired", false);
                }
            }),
            dynamicTest("return password policy error for weak password", () -> {
                RegisterRequestDTO req = baseRegisterRequest().setPassword("password123");
                clearInvocations(userRepository);
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                when(userRepository.existsByEmail("new@example.com")).thenReturn(false);

                AuthResponseDTO response = authService.register(req, request);

                assertEquals("PASSWORD_MISSING_UPPERCASE", response.getError());
                verify(userRepository, never()).save(any());
            }),
            dynamicTest("include language in parameters when provided", () -> {
                RegisterRequestDTO req = baseRegisterRequest()
                        .setLanguage("en");
                stubVerifiedPhone();
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                
                when(userRepository.findById("newuser")).thenReturn(Optional.empty());
                when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
                when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("encodedPassword");
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                
                when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    assertNotNull(user.getParameters());
                    assertEquals("en", user.getParameters().get("language"));
                    return user;
                });
                
                authService.register(req, request);
            })
        );
    }

    private AuthSessionContext buildContext() {
        return new AuthSessionContext()
            .setDeviceId("device123")
            .setDeviceInfo("Chrome on Windows")
            .setUserAgent("Mozilla/5.0")
            .setIpAddress("192.168.1.1");
    }

    private AuthResponseDTO buildAuthResponse() {
        return new AuthResponseDTO()
            .setAccessToken(null)
            .setUser(new SanitizedUserDTO())
            .setError(null);
    }

    @Test
    void register_requiresCaptchaWhenEnabled() {
        RegisterRequestDTO req = baseRegisterRequest();
        HttpServletRequest request = mock(HttpServletRequest.class);
        captchaProperties.setEnabled(true);
        try {
            assertThrows(CaptchaRequiredException.class, () -> authService.register(req, request));
            verify(userRepository, never()).save(any());
        } finally {
            captchaProperties.setEnabled(false);
        }
    }

    @Test
    void register_skipsCaptchaWhenEmailVerificationTokenPresent() {
        RegisterRequestDTO req = baseRegisterRequest();
        stubVerifiedPhone();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
        when(userRepository.findById("newuser")).thenReturn(Optional.empty());
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("encodedPassword");
        AuthSessionContext context = buildContext();
        when(authSessionService.resolveContext(request)).thenReturn(context);
        when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class)))
            .thenReturn(buildAuthResponse());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ReflectionTestUtils.setField(authService, "registerVerificationRequired", true);
        captchaProperties.setEnabled(true);
        try {
            AuthResponseDTO response = authService.register(req, request);
            assertNull(response.getError());
            verify(userRepository).save(any(User.class));
        } finally {
            captchaProperties.setEnabled(false);
            ReflectionTestUtils.setField(authService, "registerVerificationRequired", false);
        }
    }

    @Test
    void login_skipsPasswordWhenCaptchaRequired() {
        LoginRequestDTO req = new LoginRequestDTO()
                .setEmail("user@example.com")
                .setPassword(VALID_PASSWORD);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(loginAttemptThrottleService.failedAttempts(request, "user@example.com")).thenReturn(3);
        captchaProperties.setEnabled(true);
        try {
            assertThrows(CaptchaRequiredException.class, () -> authService.login(req, request));
            verify(passwordEncoder, never()).matches(any(), any());
            verify(userRepository, never()).findByEmail(any());
        } finally {
            captchaProperties.setEnabled(false);
        }
    }

    @Test
    void login_unknownEmail_runsPasswordMatchesOnTimingStub() {
        LoginRequestDTO req = new LoginRequestDTO()
                .setEmail("unknown@example.com")
                .setPassword(VALID_PASSWORD);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        Object result = authService.login(req, request);

        assertNull(result);
        verify(passwordEncoder).matches(VALID_PASSWORD, DummyIdentityTiming.BCRYPT_TIMING_STUB);
        verify(loginAttemptThrottleService).recordFailure(request, "unknown@example.com");
    }

    @Test
    void login_inactiveUser_runsPasswordMatchesOnTimingStub() {
        LoginRequestDTO req = new LoginRequestDTO()
                .setEmail("user@example.com")
                .setPassword(VALID_PASSWORD);
        HttpServletRequest request = mock(HttpServletRequest.class);

        User user = new User();
        user.setLogin("user1");
        user.setPassword("encodedPassword");
        user.setActive(false);

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));

        Object result = authService.login(req, request);

        assertNull(result);
        verify(passwordEncoder).matches(VALID_PASSWORD, DummyIdentityTiming.BCRYPT_TIMING_STUB);
        verify(passwordEncoder, never()).matches(VALID_PASSWORD, "encodedPassword");
        verify(loginAttemptThrottleService).recordFailure(request, "user@example.com");
    }

    @TestFactory
    Stream<DynamicTest> testLogin() {
        return Stream.of(
            dynamicTest("login successfully with email", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setEmail("user@example.com")
                        .setPassword(VALID_PASSWORD);
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setPassword("encodedPassword");
                user.setActive(true);
                
                when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
                when(passwordEncoder.matches(VALID_PASSWORD, "encodedPassword")).thenReturn(true);
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(eq(user), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                when(subscriptionCodeRetriever.getUserSubscriptionCode("user1")).thenReturn(null);
                when(sessionService.hasReachedLimit("user1", null)).thenReturn(false);
                
                Object result = authService.login(req, request);
                
                assertNotNull(result);
                assertTrue(result instanceof AuthResponseDTO);
                AuthResponseDTO response = (AuthResponseDTO) result;
                assertNull(response.getAccessToken());
                assertNull(response.getError());
                verify(authSessionService).createSession(eq(user), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class));
            }),
            dynamicTest("login successfully with phone", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setPhone(VERIFIED_PHONE)
                        .setPassword(VALID_PASSWORD);

                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");

                User user = new User();
                user.setLogin("user1");
                user.setPhone(VERIFIED_PHONE);
                user.setPassword("encodedPassword");
                user.setActive(true);

                when(phoneNumberNormalizer.normalize(VERIFIED_PHONE)).thenReturn(VERIFIED_PHONE);
                when(userRepository.findByPhone(VERIFIED_PHONE)).thenReturn(Optional.of(user));
                when(passwordEncoder.matches(VALID_PASSWORD, "encodedPassword")).thenReturn(true);
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(eq(user), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                when(subscriptionCodeRetriever.getUserSubscriptionCode("user1")).thenReturn(null);
                when(sessionService.hasReachedLimit("user1", null)).thenReturn(false);

                Object result = authService.login(req, request);

                assertNotNull(result);
                assertTrue(result instanceof AuthResponseDTO);
            }),
            dynamicTest("login successfully with login", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setLogin("user1")
                        .setPassword(VALID_PASSWORD);
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                
                User user = new User();
                user.setLogin("user1");
                user.setPassword("encodedPassword");
                user.setActive(true);
                
                when(userRepository.findById("user1")).thenReturn(Optional.of(user));
                when(passwordEncoder.matches(VALID_PASSWORD, "encodedPassword")).thenReturn(true);
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(eq(user), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                when(subscriptionCodeRetriever.getUserSubscriptionCode("user1")).thenReturn(null);
                when(sessionService.hasReachedLimit("user1", null)).thenReturn(false);
                
                Object result = authService.login(req, request);
                
                assertNotNull(result);
                assertTrue(result instanceof AuthResponseDTO);
            }),
            dynamicTest("return null for non-existent user", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setEmail("nonexistent@example.com")
                        .setPassword(VALID_PASSWORD);
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(userRepository.findByEmail("nonexistent@example.com")).thenReturn(Optional.empty());
                
                Object result = authService.login(req, request);
                
                assertNull(result);
            }),
            dynamicTest("return null for incorrect password", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setEmail("user@example.com")
                        .setPassword("wrongpassword");
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                
                User user = new User();
                user.setLogin("user1");
                user.setPassword("encodedPassword");
                user.setActive(true);
                
                when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
                when(passwordEncoder.matches("wrongpassword", "encodedPassword")).thenReturn(false);
                
                Object result = authService.login(req, request);
                
                assertNull(result);
            }),
            dynamicTest("return null for inactive user", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setEmail("user@example.com")
                        .setPassword(VALID_PASSWORD);
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                
                User user = new User();
                user.setLogin("user1");
                user.setPassword("encodedPassword");
                user.setActive(false);
                
                when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
                
                Object result = authService.login(req, request);
                
                assertNull(result);
            }),
            dynamicTest("return SessionLimitResponse when limit reached and new device", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setEmail("user@example.com")
                        .setPassword(VALID_PASSWORD);
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                
                User user = new User();
                user.setLogin("user1");
                user.setPassword("encodedPassword");
                user.setActive(true);
                
                ActiveSession existingSession = new ActiveSession();
                existingSession.setDeviceId("device456");
                
                when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
                when(passwordEncoder.matches(VALID_PASSWORD, "encodedPassword")).thenReturn(true);
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(subscriptionCodeRetriever.getUserSubscriptionCode("user1")).thenReturn("BASIC");
                when(sessionService.hasReachedLimit("user1", "BASIC")).thenReturn(true);
                when(sessionService.getActiveSessions("user1")).thenReturn(List.of(existingSession));
                when(sessionService.getMaxSessions("BASIC")).thenReturn(1);
                
                Object result = authService.login(req, request);
                
                assertNotNull(result);
                assertTrue(result instanceof SessionLimitResponseDTO);
                SessionLimitResponseDTO response = (SessionLimitResponseDTO) result;
                assertEquals("SESSION_LIMIT_EXCEEDED", response.getError());
                assertEquals(1, response.getMaxSessions());
            }),
            dynamicTest("return MFA challenge when enabled", () -> {
                clearInvocations(authSessionService);
                LoginRequestDTO req = new LoginRequestDTO()
                        .setEmail("user@example.com")
                        .setPassword(VALID_PASSWORD);

                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");

                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setPassword("encodedPassword");
                user.setActive(true);
                user.setMfa(new UserMfaSettings()
                    .setEnabled(true)
                    .setMethod(MfaMethod.TOTP)
                    .setTotpSecret("SECRET"));

                when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
                when(passwordEncoder.matches(VALID_PASSWORD, "encodedPassword")).thenReturn(true);
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(eq(user), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                when(subscriptionCodeRetriever.getUserSubscriptionCode("user1")).thenReturn(null);
                when(sessionService.hasReachedLimit("user1", null)).thenReturn(false);

                Object result = authService.login(req, request);

                assertNotNull(result);
                assertTrue(result instanceof AuthResponseDTO);
                verify(mfaChallengeService, never()).createChallenge(any(), anyBoolean());
                verify(authSessionService).createSession(eq(user), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class));
            }),
            dynamicTest("repair MFA state when TOTP secret exists", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setLogin("user1")
                        .setPassword(VALID_PASSWORD);

                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");

                UserMfaSettings mfaSettings = new UserMfaSettings()
                    .setEnabled(false)
                    .setTotpSecret("SECRET");
                User user = new User();
                user.setLogin("user1");
                user.setPassword("encodedPassword");
                user.setActive(true);
                user.setMfa(mfaSettings);

                when(userRepository.findById("user1")).thenReturn(Optional.of(user));
                when(passwordEncoder.matches(VALID_PASSWORD, "encodedPassword")).thenReturn(true);
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(eq(user), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                when(subscriptionCodeRetriever.getUserSubscriptionCode("user1")).thenReturn(null);
                when(sessionService.hasReachedLimit("user1", null)).thenReturn(false);

                Object result = authService.login(req, request);

                assertNotNull(result);
                assertTrue(result instanceof AuthResponseDTO);
                assertFalse(user.getMfa().isEnabled());
                assertNull(user.getMfa().getMethod());
                verify(mfaChallengeService, never()).createChallenge(any(), anyBoolean());
                verify(authSessionService).createSession(eq(user), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class));
                verify(userRepository, never()).save(user);
            }),
            dynamicTest("allow login when limit reached but device has existing session", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setEmail("user@example.com")
                        .setPassword(VALID_PASSWORD);
                
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
                
                User user = new User();
                user.setLogin("user1");
                user.setPassword("encodedPassword");
                user.setActive(true);
                
                ActiveSession existingSession = new ActiveSession();
                existingSession.setDeviceId("device123");
                
                when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
                when(passwordEncoder.matches(VALID_PASSWORD, "encodedPassword")).thenReturn(true);
                AuthSessionContext context = buildContext();
                when(authSessionService.resolveContext(request)).thenReturn(context);
                when(authSessionService.createSession(eq(user), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(buildAuthResponse());
                when(subscriptionCodeRetriever.getUserSubscriptionCode("user1")).thenReturn("BASIC");
                when(sessionService.hasReachedLimit("user1", "BASIC")).thenReturn(true);
                when(sessionService.getActiveSessions("user1")).thenReturn(List.of(existingSession));
                
                Object result = authService.login(req, request);
                
                assertNotNull(result);
                assertTrue(result instanceof AuthResponseDTO);
            }),
            dynamicTest("throw exception for null request", () -> {
                LoginRequestDTO req = new LoginRequestDTO()
                        .setEmail("user@example.com")
                        .setPassword(VALID_PASSWORD);

                assertThrows(jakarta.validation.ConstraintViolationException.class, () -> {
                    authService.login(req, null);
                });
            }),
            dynamicTest("throw exception for null login request", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);

                assertThrows(jakarta.validation.ConstraintViolationException.class, () -> {
                    authService.login(null, request);
                });
            })
        );
    }
}

