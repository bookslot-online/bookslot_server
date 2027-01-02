package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.shop.PhoneOrderInviteProperties;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.PhoneOrderInviteCompleteRequestDTO;
import com.panasiuk.pidkati.dto.users.PhoneOrderInviteValidateResponseDTO;
import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.VenueCustomerAccountStatus;
import com.panasiuk.pidkati.model.users.PhoneOrderAccountInviteToken;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.users.PhoneOrderAccountInviteTokenRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.EmailVerificationService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import com.panasiuk.pidkati.service.users.PasswordResetTokens;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import com.panasiuk.pidkati.security.auth.ServletResponses;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Issues, validates and consumes one-time SMS invite links that let a
 * phone-order customer complete a phone-only account (set email + password).
 *
 * <p>The phone is treated as already verified — venue staff confirmed it during
 * the call — so the only remaining step is verifying the email the customer
 * picks and setting a password. After completion the customer is signed in and
 * lands on their orders page.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PhoneOrderInviteService {

    private final PhoneOrderAccountInviteTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final ShopOrderRepository shopOrderRepository;
    private final EmailVerificationService emailVerificationService;
    private final PhoneOrderInviteSmsService inviteSmsService;
    private final AuthSessionService authSessionService;
    private final PhoneOrderInviteProperties properties;
    private final Clock clock;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final AvailabilityCheckCache availabilityCheckCache;

    /**
     * Issues a fresh invite token for a phone-only customer and sends the SMS.
     * Any prior unconsumed tokens for the same user are invalidated first so
     * only the latest link works.
     */
    @Transactional
    public void issueInvite(User user, ShopOrder order) {
        if (user == null || StringUtils.isBlank(user.getPhone())) {
            return;
        }
        invalidateActiveTokens(user.getLogin());

        Instant now = clock.instant();
        String tokenValue = UUID.randomUUID().toString();
        PhoneOrderAccountInviteToken token = new PhoneOrderAccountInviteToken()
                .setId(UUID.randomUUID().toString())
                .setTokenHash(PasswordResetTokens.sha256Hex(tokenValue))
                .setUserLogin(user.getLogin())
                .setOrderId(order != null ? order.getId() : null)
                .setPhone(user.getPhone())
                .setCreatedAt(now)
                .setExpiresAt(now.plusSeconds(properties.getTokenTtlSeconds()))
                .setConsumed(false);
        tokenRepository.save(token);

        inviteSmsService.sendInvite(user, order, tokenValue);
    }

    /**
     * Validates an invite token without consuming it (used by the complete-account
     * page to pre-fill the customer's name and show the masked phone / order).
     */
    public PhoneOrderInviteValidateResponseDTO validateInvite(String tokenValue) {
        PhoneOrderAccountInviteToken token = requireValidToken(tokenValue);
        User user = userRepository.findById(token.getUserLogin())
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired invite link"));
        ShopOrder order = token.getOrderId() != null
                ? shopOrderRepository.findById(token.getOrderId()).orElse(null)
                : null;

        return new PhoneOrderInviteValidateResponseDTO()
                .setFirstName(user.getFirstName())
                .setLastName(user.getLastName())
                .setPhoneMasked(maskPhone(user.getPhone()))
                .setOrderId(order != null ? order.getId() : null)
                .setAccountStatus(VenueCustomerAccountStatusResolver.resolve(user));
    }

    /**
     * Completes a phone-only account: verifies the email, sets email + password,
     * consumes the invite token and signs the customer in.
     */
    @Transactional
    public AuthResponseDTO completeAccount(PhoneOrderInviteCompleteRequestDTO request, HttpServletRequest httpRequest) {
        if (request == null) {
            throw new IllegalArgumentException("Request is required");
        }
        PhoneOrderAccountInviteToken token = requireValidToken(request.getToken());

        User user = userRepository.findById(token.getUserLogin())
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired invite link"));
        if (VenueCustomerAccountStatusResolver.resolve(user) == VenueCustomerAccountStatus.COMPLETE) {
            throw new IllegalStateException("Account is already complete");
        }

        String email = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email is already in use");
        }

        emailVerificationService.consumeToken(
                request.getEmailVerificationToken(),
                email,
                EmailVerificationPurpose.COMPLETE_ACCOUNT,
                null);

        user.setEmail(email);
        user.setPassword(encodePassword(request.getPassword()));
        if (StringUtils.isNotBlank(request.getLocale())) {
            user.setLocale(request.getLocale().trim());
        }
        if (StringUtils.isNotBlank(request.getLanguage())) {
            java.util.Map<String, Object> params = user.getParameters() != null
                    ? new java.util.HashMap<>(user.getParameters())
                    : new java.util.HashMap<>();
            params.put("language", request.getLanguage().trim());
            user.setParameters(params);
        }
        UserPasswordCredentials.enable(user);
        User saved = userRepository.save(user);
        availabilityCheckCache.markUserTaken(saved);

        token.setConsumed(true);
        tokenRepository.save(token);

        AuthSessionContext context = authSessionService.resolveContext(httpRequest);
        return authSessionService.createSession(saved, context, httpRequest, ServletResponses.current()).setNewUser(true);
    }

    private PhoneOrderAccountInviteToken requireValidToken(String tokenValue) {
        if (StringUtils.isBlank(tokenValue)) {
            throw new IllegalArgumentException("Invalid or expired invite link");
        }
        PhoneOrderAccountInviteToken token = tokenRepository
                .findByTokenHashAndConsumedFalse(PasswordResetTokens.sha256Hex(tokenValue.trim()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired invite link"));
        if (token.getExpiresAt() == null || token.getExpiresAt().isBefore(clock.instant())) {
            throw new IllegalArgumentException("Invalid or expired invite link");
        }
        return token;
    }

    private void invalidateActiveTokens(String userLogin) {
        if (StringUtils.isBlank(userLogin)) {
            return;
        }
        List<PhoneOrderAccountInviteToken> active = tokenRepository.findByUserLoginAndConsumedFalse(userLogin);
        for (PhoneOrderAccountInviteToken existing : active) {
            existing.setConsumed(true);
        }
        if (!active.isEmpty()) {
            tokenRepository.saveAll(active);
        }
    }

    private static String normalizeEmail(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    private static String maskPhone(String phone) {
        if (StringUtils.isBlank(phone) || phone.length() < 4) {
            return phone;
        }
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.length() < 4) {
            return phone;
        }
        String lastFour = digits.substring(digits.length() - 4);
        return "+" + "*".repeat(Math.max(0, digits.length() - 4)) + lastFour;
    }

    private String encodePassword(String raw) {
        if (StringUtils.isBlank(raw) || raw.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters");
        }
        return passwordEncoder.encode(raw);
    }
}

