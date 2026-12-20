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
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PhoneOrderInviteServiceTest {

    private static final String LOGIN = "phone380501234567";
    private static final String PHONE = "+380501234567";
    private static final String ORDER_ID = "order-123";
    private static final String TOKEN = "invite-token-abc";
    private static final String TOKEN_HASH = PasswordResetTokens.sha256Hex(TOKEN);

    @Mock private PhoneOrderAccountInviteTokenRepository tokenRepository;
    @Mock private UserRepository userRepository;
    @Mock private ShopOrderRepository shopOrderRepository;
    @Mock private EmailVerificationService emailVerificationService;
    @Mock private PhoneOrderInviteSmsService inviteSmsService;
    @Mock private AuthSessionService authSessionService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AvailabilityCheckCache availabilityCheckCache;
    @Mock private HttpServletRequest httpRequest;

    private PhoneOrderInviteService service;

    @BeforeEach
    void setUp() {
        PhoneOrderInviteProperties properties = new PhoneOrderInviteProperties().setTokenTtlSeconds(604_800);
        Clock clock = Clock.fixed(Instant.parse("2026-08-06T18:00:00Z"), ZoneOffset.UTC);
        service = new PhoneOrderInviteService(
                tokenRepository, userRepository, shopOrderRepository, emailVerificationService,
                inviteSmsService, authSessionService, properties, clock, passwordEncoder,
                availabilityCheckCache);
    }

    @Test
    void issueInvite_invalidatesPriorTokens_savesNewToken_sendsSms() {
        User user = phoneOnlyUser();
        ShopOrder order = new ShopOrder().setId(ORDER_ID);
        PhoneOrderAccountInviteToken prior = new PhoneOrderAccountInviteToken().setId("old-id").setUserLogin(LOGIN);
        when(tokenRepository.findByUserLoginAndConsumedFalse(eq(LOGIN))).thenReturn(List.of(prior));

        service.issueInvite(user, order);

        verify(tokenRepository).saveAll(List.of(prior));
        assertThat(prior.isConsumed()).isTrue();
        ArgumentCaptor<PhoneOrderAccountInviteToken> captor = ArgumentCaptor.forClass(PhoneOrderAccountInviteToken.class);
        ArgumentCaptor<String> smsToken = ArgumentCaptor.forClass(String.class);
        verify(tokenRepository).save(captor.capture());
        verify(inviteSmsService).sendInvite(eq(user), eq(order), smsToken.capture());
        PhoneOrderAccountInviteToken saved = captor.getValue();
        String raw = smsToken.getValue();
        assertThat(saved.getUserLogin()).isEqualTo(LOGIN);
        assertThat(saved.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(saved.getPhone()).isEqualTo(PHONE);
        assertThat(saved.isConsumed()).isFalse();
        assertThat(saved.getExpiresAt()).isNotNull();
        assertThat(saved.getId()).isNotBlank();
        assertThat(saved.getId()).isNotEqualTo(raw);
        assertThat(saved.getTokenHash()).isNotEqualTo(raw);
        assertThat(saved.getTokenHash()).isEqualTo(PasswordResetTokens.sha256Hex(raw));
    }

    @Test
    void issueInvite_skipsWhenUserHasNoPhone() {
        service.issueInvite(new User().setLogin(LOGIN), new ShopOrder().setId(ORDER_ID));
        verifyNoInteractions(tokenRepository);
        verifyNoInteractions(inviteSmsService);
    }

    @Test
    void validateInvite_returnsMaskedPhoneAndStatus() {
        User user = phoneOnlyUser();
        ShopOrder order = new ShopOrder().setId(ORDER_ID);
        when(tokenRepository.findByTokenHashAndConsumedFalse(eq(TOKEN_HASH))).thenReturn(Optional.of(validToken()));
        when(userRepository.findById(eq(LOGIN))).thenReturn(Optional.of(user));
        when(shopOrderRepository.findById(eq(ORDER_ID))).thenReturn(Optional.of(order));

        PhoneOrderInviteValidateResponseDTO result = service.validateInvite(TOKEN);

        assertThat(result.getFirstName()).isEqualTo("Ivan");
        assertThat(result.getLastName()).isEqualTo("Petrenko");
        assertThat(result.getPhoneMasked()).contains("4567");
        assertThat(result.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(result.getAccountStatus()).isEqualTo(VenueCustomerAccountStatus.PHONE_ONLY);
    }

    @Test
    void validateInvite_expiredToken_throws() {
        PhoneOrderAccountInviteToken expired = validToken().setExpiresAt(Instant.parse("2026-01-01T00:00:00Z"));
        when(tokenRepository.findByTokenHashAndConsumedFalse(eq(TOKEN_HASH))).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.validateInvite(TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void validateInvite_consumedToken_throws() {
        when(tokenRepository.findByTokenHashAndConsumedFalse(eq(TOKEN_HASH))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.validateInvite(TOKEN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void completeAccount_setsEmailAndPassword_andSignsIn() {
        User user = phoneOnlyUser();
        when(tokenRepository.findByTokenHashAndConsumedFalse(eq(TOKEN_HASH))).thenReturn(Optional.of(validToken()));
        when(userRepository.findById(eq(LOGIN))).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail(eq("ivan@example.com"))).thenReturn(false);
        when(passwordEncoder.encode(eq("secret123"))).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(authSessionService.resolveContext(eq(httpRequest)))
                .thenReturn(new AuthSessionContext().setDeviceId("dev").setDeviceInfo("info"));
        when(authSessionService.createSession(any(User.class), any(AuthSessionContext.class), any(), any()))
                .thenReturn(new AuthResponseDTO().setAccessToken(null).setNewUser(true));

        PhoneOrderInviteCompleteRequestDTO req = new PhoneOrderInviteCompleteRequestDTO();
        req.setToken(TOKEN);
        req.setEmail("ivan@example.com");
        req.setPassword("secret123");
        req.setEmailVerificationToken("email-token");
        req.setLocale("uk-UA");
        req.setLanguage("uk");

        AuthResponseDTO result = service.completeAccount(req, httpRequest);

        assertThat(result.getAccessToken()).isNull();
        assertThat(user.getEmail()).isEqualTo("ivan@example.com");
        assertThat(user.getPassword()).isEqualTo("hashed");
        verify(emailVerificationService).consumeToken(eq("email-token"), eq("ivan@example.com"),
                eq(EmailVerificationPurpose.COMPLETE_ACCOUNT), eq(null));
        ArgumentCaptor<PhoneOrderAccountInviteToken> tokenCaptor = ArgumentCaptor.forClass(PhoneOrderAccountInviteToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        assertThat(tokenCaptor.getValue().isConsumed()).isTrue();
    }

    @Test
    void completeAccount_emailAlreadyInUse_throws() {
        User user = phoneOnlyUser();
        when(tokenRepository.findByTokenHashAndConsumedFalse(eq(TOKEN_HASH))).thenReturn(Optional.of(validToken()));
        when(userRepository.findById(eq(LOGIN))).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail(eq("taken@example.com"))).thenReturn(true);

        PhoneOrderInviteCompleteRequestDTO req = new PhoneOrderInviteCompleteRequestDTO();
        req.setToken(TOKEN);
        req.setEmail("taken@example.com");
        req.setPassword("secret123");
        req.setEmailVerificationToken("email-token");

        assertThatThrownBy(() -> service.completeAccount(req, httpRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already in use");
        verify(emailVerificationService, never()).consumeToken(any(), any(), any(), any());
    }

    @Test
    void completeAccount_alreadyCompleteAccount_throws() {
        User complete = phoneOnlyUser().setEmail("ivan@example.com").setPassword("hashed");
        when(tokenRepository.findByTokenHashAndConsumedFalse(eq(TOKEN_HASH))).thenReturn(Optional.of(validToken()));
        when(userRepository.findById(eq(LOGIN))).thenReturn(Optional.of(complete));

        PhoneOrderInviteCompleteRequestDTO req = new PhoneOrderInviteCompleteRequestDTO();
        req.setToken(TOKEN);
        req.setEmail("new@example.com");
        req.setPassword("secret123");
        req.setEmailVerificationToken("email-token");

        assertThatThrownBy(() -> service.completeAccount(req, httpRequest))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already complete");
    }

    @Test
    void completeAccount_consumeOnce_secondUseRejected() {
        User user = phoneOnlyUser();
        PhoneOrderAccountInviteToken stored = validToken();
        when(tokenRepository.findByTokenHashAndConsumedFalse(eq(TOKEN_HASH)))
                .thenAnswer(inv -> stored.isConsumed() ? Optional.empty() : Optional.of(stored));
        when(userRepository.findById(eq(LOGIN))).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail(eq("ivan@example.com"))).thenReturn(false);
        when(passwordEncoder.encode(eq("secret123"))).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(authSessionService.resolveContext(eq(httpRequest)))
                .thenReturn(new AuthSessionContext().setDeviceId("dev").setDeviceInfo("info"));
        when(authSessionService.createSession(any(User.class), any(AuthSessionContext.class), any(), any()))
                .thenReturn(new AuthResponseDTO().setAccessToken(null).setNewUser(true));

        PhoneOrderInviteCompleteRequestDTO req = new PhoneOrderInviteCompleteRequestDTO();
        req.setToken(TOKEN);
        req.setEmail("ivan@example.com");
        req.setPassword("secret123");
        req.setEmailVerificationToken("email-token");

        service.completeAccount(req, httpRequest);
        assertThat(stored.isConsumed()).isTrue();

        assertThatThrownBy(() -> service.completeAccount(req, httpRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expired");
        verify(tokenRepository, never()).findByTokenHashAndConsumedFalse(TOKEN);
    }

    private User phoneOnlyUser() {
        return new User()
                .setLogin(LOGIN)
                .setPhone(PHONE)
                .setFirstName("Ivan")
                .setLastName("Petrenko")
                .setLocale("uk-UA");
    }

    private PhoneOrderAccountInviteToken validToken() {
        return new PhoneOrderAccountInviteToken()
                .setId("invite-doc-id")
                .setTokenHash(TOKEN_HASH)
                .setUserLogin(LOGIN)
                .setOrderId(ORDER_ID)
                .setPhone(PHONE)
                .setCreatedAt(Instant.parse("2026-08-06T18:00:00Z"))
                .setExpiresAt(Instant.parse("2026-08-13T18:00:00Z"))
                .setConsumed(false);
    }
}
