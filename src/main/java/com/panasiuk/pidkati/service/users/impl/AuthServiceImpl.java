package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.common.utils.SubscriptionCodeRetriever;
import com.panasiuk.pidkati.dto.users.ActiveSessionDTO;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.LoginRequestDTO;
import com.panasiuk.pidkati.dto.users.RegisterRequestDTO;
import com.panasiuk.pidkati.dto.users.SessionLimitResponseDTO;
import com.panasiuk.pidkati.model.security.MfaMethod;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.ActiveSession;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import com.panasiuk.pidkati.model.phone.PhoneVerificationPurpose;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.EmailVerificationService;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.phone.PhoneVerificationService;
import org.apache.commons.lang3.StringUtils;
import com.panasiuk.pidkati.service.security.LoginCaptchaGate;
import com.panasiuk.pidkati.service.security.MfaChallengeService;
import com.panasiuk.pidkati.service.users.AccountDeletionService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.AuthService;
import com.panasiuk.pidkati.service.users.DummyIdentityTiming;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import com.panasiuk.pidkati.service.users.LoginAttemptThrottleService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.service.users.PasswordPolicyValidator;
import com.panasiuk.pidkati.service.users.UserEmailLookup;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import com.panasiuk.pidkati.security.auth.ServletResponses;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Implementation of authentication service.
 * <p>
 * This service handles user authentication operations including registration,
 * login, and availability checking for usernames and emails.
 * </p>
 * 
 * <p>
 * The service integrates with session management to enforce session limits
 * based on user subscription plans.
 * </p>
 * 
 * @author Denys Panasiuk
 * @since 1.0
 */
@Service
@RequiredArgsConstructor
@SuppressWarnings("null")
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ActiveSessionService sessionService;
    private final SubscriptionCodeRetriever subscriptionCodeRetriever;
    private final AuthSessionService authSessionService;
    private final MfaChallengeService mfaChallengeService;
    private final LoginAttemptThrottleService loginAttemptThrottleService;
    private final LoginCaptchaGate loginCaptchaGate;
    private final PhoneVerificationService phoneVerificationService;
    private final EmailVerificationService emailVerificationService;
    private final PhoneNumberNormalizer phoneNumberNormalizer;
    private final AccountDeletionService accountDeletionService;
    private final AvailabilityCheckCache availabilityCheckCache;
    private final UserEmailLookup userEmailLookup;
    private final DeviceUtils deviceUtils;

    @Value("${bookslot.register.verification-required:true}")
    private boolean registerVerificationRequired;
    
    /**
     * Checks the availability of a login and email.
     * 
     * <p>
     * This method checks if the provided login and phone are available for registration.
     * A login is available if no user with that ID exists. Email is always reported
     * available so this public endpoint cannot be used as an existence oracle.
     * </p>
     * 
     * @param login the login to check, can be null or empty
     * @param email the email to check, can be null or empty
     * @return a map containing "loginAvailable" and "emailAvailable" boolean values
     */
    @Override
    public Map<String, Boolean> checkAvailability(
            String login,
            String email,
            String phone,
            String excludeLogin) {
        boolean loginAvailable = true;
        boolean emailAvailable = true;
        boolean phoneAvailable = true;

        if (login != null && !login.isBlank()) {
            String trimmedLogin = Objects.requireNonNull(login, "login").trim();
            loginAvailable = availabilityCheckCache.getLogin(trimmedLogin)
                    .orElseGet(() -> {
                        boolean available = userRepository.findById(trimmedLogin).isEmpty();
                        availabilityCheckCache.putLogin(trimmedLogin, available);
                        return available;
                    });
        }
        // Public check-availability must not be an email-existence oracle.
        if (phone != null && !phone.isBlank()) {
            String normalizedPhone = phoneNumberNormalizer.normalize(phone.trim());
            String exclude = StringUtils.trimToNull(excludeLogin);
            phoneAvailable = availabilityCheckCache.getPhone(normalizedPhone, exclude)
                    .orElseGet(() -> {
                        boolean available = resolvePhoneAvailable(normalizedPhone, exclude);
                        availabilityCheckCache.putPhone(normalizedPhone, exclude, available);
                        return available;
                    });
        }

        return Map.of(
            "loginAvailable", loginAvailable,
            "emailAvailable", emailAvailable,
            "phoneAvailable", phoneAvailable
        );
    }

    private boolean resolvePhoneAvailable(String normalizedPhone, String excludeLogin) {
        Optional<User> owner = userRepository.findByPhone(normalizedPhone);
        if (owner.isEmpty()) {
            return true;
        }
        return excludeLogin != null && excludeLogin.equals(owner.get().getLogin());
    }

    /**
     * Registers a new user account.
     * 
     * <p>
     * This method creates a new user account with the provided information.
     * It validates that the login and email are not already taken, creates the user,
     * and immediately creates an active session for the newly registered user.
     * </p>
     * 
     * <p>
     * The user is created with default values:
     * <ul>
     *   <li>Locale: "uk-UA" (if not provided)</li>
     *   <li>Zone ID: "Europe/Kyiv" (if not provided)</li>
     *   <li>Age: 0</li>
     *   <li>Active: true</li>
     *   <li>Roles: ["USER"]</li>
     * </ul>
     * </p>
     * 
     * @param req the registration request containing user information, must not be null
     * @param request the HTTP servlet request for device information, must not be null
     * @return an AuthResponse containing the access token and user information, or an error code
     */
    @Override
    public AuthResponseDTO register(RegisterRequestDTO req,
                                    HttpServletRequest request) {
        if (req == null) {
            throw new IllegalArgumentException("Registration request cannot be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("HTTP request cannot be null");
        }
        if (req.getPassword() == null || req.getPassword().isBlank()) {
            throw new IllegalArgumentException("Password is required");
        }
        String passwordPolicyError = PasswordPolicyValidator.policyErrorCode(req.getPassword());
        if (passwordPolicyError != null) {
            return new AuthResponseDTO()
                    .setAccessToken(null)
                    .setUser(null)
                    .setError(passwordPolicyError);
        }

        if (req.getEmail() == null || req.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email cannot be blank");
        }
        if (req.getLogin() == null || req.getLogin().isBlank()) {
            throw new IllegalArgumentException("Login cannot be blank");
        }
        String email = userEmailLookup.forStorage(req.getEmail());
        String login = Objects.requireNonNull(req.getLogin(), "login").trim();

        if (userRepository.findById(login).isPresent()) {
            return new AuthResponseDTO()
                    .setAccessToken(null)
                    .setUser(null)
                    .setError("LOGIN_TAKEN");
        }
        if (userEmailLookup.taken(req.getEmail())) {
            return new AuthResponseDTO()
                    .setAccessToken(null)
                    .setUser(null)
                    .setError("EMAIL_TAKEN");
        }
        if (req.getTermsAcceptedAt() == null) {
            return new AuthResponseDTO()
                    .setAccessToken(null)
                    .setUser(null)
                    .setError("TERMS_REQUIRED");
        }

        boolean phoneBlank = req.getPhone() == null || req.getPhone().isBlank();
        String phone = phoneBlank ? null : phoneNumberNormalizer.normalize(req.getPhone());
        if (registerVerificationRequired) {
            if (StringUtils.isBlank(req.getEmailVerificationToken())) {
                return new AuthResponseDTO()
                        .setAccessToken(null)
                        .setUser(null)
                        .setError("EMAIL_VERIFICATION_REQUIRED");
            }
            emailVerificationService.consumeToken(
                req.getEmailVerificationToken(),
                email,
                EmailVerificationPurpose.REGISTER,
                null
            );
            if (!phoneBlank) {
                phoneVerificationService.consumeToken(
                    req.getPhoneVerificationToken(),
                    phone,
                    PhoneVerificationPurpose.REGISTER,
                    null
                );
            }
        }

        User user = new User();
        user.setLogin(login);
        user.setEmail(email);
        user.setCanonicalEmail(email);
        String first = req.getFirstName() != null && !req.getFirstName().isBlank()
                ? req.getFirstName().trim()
                : "—";
        String last = req.getLastName() != null && !req.getLastName().isBlank()
                ? req.getLastName().trim()
                : "—";
        user.setFirstName(first);
        user.setLastName(last);
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setPhone(phone);
        user.setLocale(req.getLocale() != null ? req.getLocale() : "uk-UA");
        user.setZoneId(req.getZoneId() != null ? req.getZoneId() : "Europe/Kyiv");
        user.setAge(java.math.BigDecimal.ZERO);
        user.setNote(null);
        user.setActive(true);
        user.setRoles(List.of("USER"));
        Map<String, Object> params = new java.util.HashMap<>();
        if (req.getLanguage() != null) {
            params.put("language", req.getLanguage());
        }
        user.setParameters(params);
        user.setExpirationDate((java.time.LocalDateTime) null);
        user.setTermsAcceptedAt(req.getTermsAcceptedAt());
        UserPasswordCredentials.enable(user);

        user = userRepository.save(user);

        availabilityCheckCache.markUserTaken(user);

        AuthSessionContext context = authSessionService.resolveContext(request);
        AuthResponseDTO response = authSessionService.createSession(user, context, request, ServletResponses.current());
        return response.setNewUser(true);
    }

    /**
     * Authenticates a user and creates a session.
     * 
     * <p>
     * This method handles user login by:
     * <ol>
     *   <li>Finding the user by email or login</li>
     *   <li>Validating the password</li>
     *   <li>Checking if the user is active</li>
     *   <li>Checking session limits based on subscription</li>
     *   <li>Creating or updating the session</li>
     *   <li>Generating an access token</li>
     * </ol>
     * </p>
     * 
     * <p>
     * If the user has reached their session limit and the current device doesn't
     * have an existing session, a SessionLimitResponse is returned with information
     * about active sessions.
     * </p>
     * 
     * @param req the login request containing credentials, must not be null
     * @param request the HTTP servlet request for device information, must not be null
     * @return an AuthResponse with token and user info, a SessionLimitResponse if limit exceeded, or null if authentication fails
     */
    @Override
    public Object login(LoginRequestDTO req, HttpServletRequest request) {
        if (req == null) {
            throw new IllegalArgumentException("Login request cannot be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("HTTP request cannot be null");
        }

        String identifier = loginThrottleIdentifier(req);
        loginAttemptThrottleService.assertAllowed(request, identifier);
        loginCaptchaGate.assertSatisfied(
            loginAttemptThrottleService.failedAttempts(request, identifier),
            req.getCaptchaToken(),
            deviceUtils.getClientIpAddress(request)
        );

        Optional<User> userOpt;
        if (req.getEmail() != null && !req.getEmail().isBlank()) {
            userOpt = userEmailLookup.findAccount(req.getEmail());
        } else if (req.getPhone() != null && !req.getPhone().isBlank()) {
            String phone = phoneNumberNormalizer.normalize(req.getPhone().trim());
            userOpt = userRepository.findByPhone(phone);
        } else if (req.getLogin() != null && !req.getLogin().isBlank()) {
            userOpt = userRepository.findById(Objects.requireNonNull(req.getLogin(), "login").trim());
        } else {
            throw new IllegalArgumentException("Email or phone is required");
        }

        if (userOpt.isEmpty()) {
            DummyIdentityTiming.padUnknownIdentity(passwordEncoder, req.getPassword());
            loginAttemptThrottleService.recordFailure(request, identifier);
            return null; // Will be handled as 401
        }

        User user = userOpt.get();
        if (!user.isActive() && !accountDeletionService.isPendingDeletion(user)) {
            loginAttemptThrottleService.recordFailure(request, identifier);
            return null; // Will be handled as 403
        }

        if (!passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            loginAttemptThrottleService.recordFailure(request, identifier);
            return null; // Will be handled as 401
        }

        loginAttemptThrottleService.clearOnSuccess(request, identifier);
        accountDeletionService.restoreIfPendingDeletion(user);

        // Generate device ID and check session limit
        AuthSessionContext context = authSessionService.resolveContext(request);
        String deviceId = context.getDeviceId();

        // Check if user has reached session limit
        String subscriptionCode = subscriptionCodeRetriever.getUserSubscriptionCode(user.getLogin());
        if (sessionService.hasReachedLimit(user.getLogin(), subscriptionCode)) {
            // Check if this device already has a session
            List<ActiveSession> allSessions = sessionService.getActiveSessions(user.getLogin());
            boolean hasExistingSession = allSessions.stream()
                .anyMatch(s -> s.getDeviceId().equals(deviceId));

            if (!hasExistingSession) {
                // User has reached limit and this is a new device
                List<ActiveSessionDTO> sessions = allSessions.stream()
                    .map(s -> ActiveSessionDTO.from(s, deviceId))
                    .collect(Collectors.toList());

                return new SessionLimitResponseDTO()
                        .setError("SESSION_LIMIT_EXCEEDED")
                        .setMessage("Maximum number of active sessions reached. Please remove a session to continue.")
                        .setActiveSessions(sessions)
                        .setMaxSessions(sessionService.getMaxSessions(subscriptionCode));
            }
        }

        if (isMfaRequired(user)) {
            return mfaChallengeService.createChallenge(user, false);
        }

        return authSessionService.createSession(user, context, request, ServletResponses.current());
    }

    private String loginThrottleIdentifier(LoginRequestDTO req) {
        if (req.getEmail() != null && !req.getEmail().isBlank()) {
            return req.getEmail().trim().toLowerCase(Locale.ROOT);
        }
        if (req.getPhone() != null && !req.getPhone().isBlank()) {
            return phoneNumberNormalizer.normalize(req.getPhone().trim());
        }
        if (req.getLogin() != null && !req.getLogin().isBlank()) {
            return req.getLogin().trim();
        }
        return "";
    }

    private boolean isMfaRequired(User user) {
        UserMfaSettings mfa = user.getMfa();
        if (mfa == null) {
            return false;
        }
        boolean hasTotpSecret = mfa.getTotpSecret() != null && !mfa.getTotpSecret().isBlank();
        boolean changed = false;
        if (mfa.getMethod() == null && hasTotpSecret) {
            mfa.setMethod(MfaMethod.TOTP);
            changed = true;
        }
        if (mfa.getMethod() != null && !mfa.isEnabled()) {
            mfa.setEnabled(true);
            changed = true;
        }
        if (mfa.getMethod() == null && mfa.isEnabled()) {
            throw new IllegalArgumentException("MFA configuration is incomplete");
        }
        if (changed) {
            userRepository.save(user);
        }
        return mfa.isEnabled() && mfa.getMethod() != null;
    }
}
