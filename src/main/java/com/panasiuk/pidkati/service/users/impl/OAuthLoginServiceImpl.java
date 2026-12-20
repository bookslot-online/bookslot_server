package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.security.MfaMethod;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.security.MfaChallengeService;
import com.panasiuk.pidkati.service.users.AccountDeletionService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import com.panasiuk.pidkati.service.users.LoginAttemptThrottleService;
import com.panasiuk.pidkati.service.users.OAuthLoginService;
import com.panasiuk.pidkati.service.users.UserEmailLookup;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import com.panasiuk.pidkati.service.users.oauth.OAuthUserInfo;
import com.panasiuk.pidkati.security.auth.ServletResponses;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OAuthLoginServiceImpl implements OAuthLoginService {

    private static final String DEFAULT_LOCALE = "uk-UA";
    private static final String DEFAULT_ZONE_ID = "Europe/Kyiv";
    private static final String DEFAULT_FIRST_NAME = "User";
    private static final String DEFAULT_LAST_NAME = "Account";
    private static final String PARAM_OAUTH_PROVIDER = "oauthProvider";
    private static final String PARAM_OAUTH_SUBJECT = "oauthSubject";
    private static final int LOGIN_MIN_LENGTH = 3;
    private static final int LOGIN_MAX_LENGTH = 32;

    private final UserRepository userRepository;
    private final UserEmailLookup userEmailLookup;
    private final PasswordEncoder passwordEncoder;
    private final AuthSessionService authSessionService;
    private final MfaChallengeService mfaChallengeService;
    private final LoginAttemptThrottleService loginAttemptThrottleService;
    private final AccountDeletionService accountDeletionService;
    private final AvailabilityCheckCache availabilityCheckCache;
    
    @Override
    public Object login(OAuthUserInfo userInfo, HttpServletRequest request) {
        String identifier = userInfo != null && userInfo.getEmail() != null ? userInfo.getEmail() : "";
        loginAttemptThrottleService.assertAllowed(request, identifier);
        try {
            validateUserInfo(userInfo);
        } catch (IllegalArgumentException e) {
            loginAttemptThrottleService.recordFailure(request, identifier);
            throw e;
        }
        String email = userEmailLookup.forStorage(userInfo.getEmail());

        Optional<User> linked = userRepository.findByOauthProviderAndOauthSubject(
            userInfo.getProvider().getId(),
            userInfo.getSubject()
        );
        Optional<User> emailAccount = userEmailLookup.findAccount(userInfo.getEmail());
        if (emailAccount.isPresent()) {
            User emailUser = emailAccount.get();
            boolean sameAccount = linked.isPresent()
                && Objects.equals(emailUser.getLogin(), linked.get().getLogin());
            if (!sameAccount) {
                throw new IllegalStateException("OAUTH_EMAIL_IN_USE");
            }
        }

        Optional<User> existing = linked;
        User user = existing.orElseGet(() -> {
            log.info("Creating new OAuth user for provider {} and email {}", userInfo.getProvider().getId(), email);
            return createUser(userInfo, email);
        });

        if (existing.isPresent()) {
            log.info("OAuth login for existing user {} via {}", user.getLogin(), userInfo.getProvider().getId());
        }

        if (!user.isActive() && !accountDeletionService.isPendingDeletion(user)) {
            throw new IllegalStateException("User is inactive");
        }

        updateOAuthParameters(user, userInfo);
        if (existing.isPresent()) {
            accountDeletionService.restoreIfPendingDeletion(user);
            user = userRepository.save(user);
        }
        boolean isNewUser = existing.isEmpty();
        if (isMfaRequired(user)) {
            Object challenge = mfaChallengeService.createChallenge(user, isNewUser);
            loginAttemptThrottleService.clearOnSuccess(request, email);
            return challenge;
        }

        AuthSessionContext context = authSessionService.resolveContext(request);
        AuthResponseDTO session = authSessionService.createSession(user, context, request, ServletResponses.current())
            .setNewUser(isNewUser);
        loginAttemptThrottleService.clearOnSuccess(request, email);
        return session;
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

    private void validateUserInfo(OAuthUserInfo userInfo) {
        if (userInfo == null) {
            throw new IllegalArgumentException("OAuth user info is required");
        }
        if (userInfo.getProvider() == null) {
            throw new IllegalArgumentException("OAuth provider is required");
        }
        if (userInfo.getEmail() == null || userInfo.getEmail().isBlank()) {
            throw new IllegalArgumentException("OAuth email is required");
        }
        if (userInfo.getSubject() == null || userInfo.getSubject().isBlank()) {
            throw new IllegalArgumentException("OAuth subject is required");
        }
        if (!userInfo.isEmailVerified()) {
            throw new IllegalArgumentException("OAuth email is not verified");
        }
    }

    private User createUser(OAuthUserInfo userInfo, String email) {
        User user = new User();
        user.setEmail(email);
        user.setCanonicalEmail(email);
        user.setLogin(generateUniqueLogin(email));
        user.setFirstName(resolveFirstName(userInfo));
        user.setLastName(resolveLastName(userInfo));
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setPhone(null);
        user.setLocale(userInfo.getLocale() != null ? userInfo.getLocale() : DEFAULT_LOCALE);
        user.setZoneId(DEFAULT_ZONE_ID);
        user.setAge(BigDecimal.ZERO);
        user.setNote(null);
        user.setActive(true);
        user.setRoles(List.of("USER"));
        user.setExpirationDate((LocalDateTime) null);

        updateOAuthParameters(user, userInfo);
        UserPasswordCredentials.disableForOAuthSignup(user);
        User saved = userRepository.save(user);
        availabilityCheckCache.markUserTaken(saved);
        return saved;
    }

    private void updateOAuthParameters(User user, OAuthUserInfo userInfo) {
        Map<String, Object> parameters = user.getParameters() != null
            ? new HashMap<>(user.getParameters())
            : new HashMap<>();
        parameters.put(PARAM_OAUTH_PROVIDER, userInfo.getProvider().getId());
        parameters.put(PARAM_OAUTH_SUBJECT, userInfo.getSubject());
        user.setParameters(parameters);
    }

    private String resolveFirstName(OAuthUserInfo userInfo) {
        if (userInfo.getFirstName() != null && !userInfo.getFirstName().isBlank()) {
            return userInfo.getFirstName().trim();
        }
        return DEFAULT_FIRST_NAME;
    }

    private String resolveLastName(OAuthUserInfo userInfo) {
        if (userInfo.getLastName() != null && !userInfo.getLastName().isBlank()) {
            return userInfo.getLastName().trim();
        }
        return DEFAULT_LAST_NAME;
    }

    private String generateUniqueLogin(String email) {
        String baseLogin = Objects.requireNonNull(normalizeLogin(email), "login");
        String candidate = baseLogin;
        int suffix = 1;
        while (userRepository.findById(Objects.requireNonNull(candidate, "login")).isPresent()) {
            String suffixValue = "-" + suffix++;
            int maxBaseLength = LOGIN_MAX_LENGTH - suffixValue.length();
            String trimmedBase = baseLogin.length() > maxBaseLength ? baseLogin.substring(0, maxBaseLength) : baseLogin;
            candidate = trimmedBase + suffixValue;
        }
        return candidate;
    }

    private String normalizeLogin(String email) {
        String localPart = email.split("@", 2)[0].toLowerCase(Locale.ROOT);
        String normalized = localPart.replaceAll("[^a-z0-9._-]", "");
        if (normalized.length() < LOGIN_MIN_LENGTH) {
            normalized = "user";
        }
        if (normalized.length() > LOGIN_MAX_LENGTH) {
            normalized = normalized.substring(0, LOGIN_MAX_LENGTH);
        }
        return normalized;
    }
}
