package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.config.users.AccountDeletionProperties;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.users.UserAccountStatus;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.AccountDeletionEmailService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SuppressWarnings("null")
class AccountDeletionServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-06-01T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void requestDeletion_marksUserPendingAndSendsEmail() {
        UserRepository userRepository = mock(UserRepository.class);
        ActiveSessionService activeSessionService = mock(ActiveSessionService.class);
        AccountDeletionEmailService emailService = mock(AccountDeletionEmailService.class);
        AccountDeletionProperties properties = new AccountDeletionProperties().setGracePeriodDays(30);

        User user = new User()
            .setLogin("user1")
            .setEmail("user@example.com")
            .setActive(true);
        when(userRepository.findById("user1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AccountDeletionServiceImpl service = new AccountDeletionServiceImpl(
            userRepository,
            activeSessionService,
            emailService,
            properties,
            CLOCK
        );

        service.requestDeletion("user1", "https://foo.trycloudflare.com");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals(UserAccountStatus.PENDING_DELETION, saved.getAccountStatus());
        assertEquals(LocalDateTime.of(2026, 6, 1, 12, 0), saved.getAccountDeletionRequestedAt());
        assertEquals(LocalDateTime.of(2026, 7, 1, 12, 0), saved.getAccountDeletionScheduledAt());
        assertNotNull(saved.getAccountDeletionCancelToken());

        verify(activeSessionService).deleteAllSessions("user1");
        verify(emailService).sendDeletionRequested(saved, saved.getAccountDeletionCancelToken(), "https://foo.trycloudflare.com");
    }

    @Test
    void cancelByToken_restoresActiveAccount() {
        UserRepository userRepository = mock(UserRepository.class);
        ActiveSessionService activeSessionService = mock(ActiveSessionService.class);
        AccountDeletionEmailService emailService = mock(AccountDeletionEmailService.class);
        AccountDeletionProperties properties = new AccountDeletionProperties();

        User user = new User()
            .setLogin("user1")
            .setAccountStatus(UserAccountStatus.PENDING_DELETION)
            .setAccountDeletionCancelToken("token-123")
            .setAccountDeletionRequestedAt(LocalDateTime.now(CLOCK))
            .setAccountDeletionScheduledAt(LocalDateTime.now(CLOCK).plusDays(30));
        when(userRepository.findByAccountDeletionCancelToken("token-123")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AccountDeletionServiceImpl service = new AccountDeletionServiceImpl(
            userRepository,
            activeSessionService,
            emailService,
            properties,
            CLOCK
        );

        service.cancelByToken("token-123");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals(UserAccountStatus.ACTIVE, saved.getAccountStatus());
        assertEquals("token-123", saved.getAccountDeletionCancelToken());
        assertNull(saved.getAccountDeletionRequestedAt());
        assertNull(saved.getAccountDeletionScheduledAt());
    }

    @Test
    void cancelByToken_isIdempotentWhenAlreadyRestored() {
        UserRepository userRepository = mock(UserRepository.class);
        ActiveSessionService activeSessionService = mock(ActiveSessionService.class);
        AccountDeletionEmailService emailService = mock(AccountDeletionEmailService.class);
        AccountDeletionProperties properties = new AccountDeletionProperties();

        User user = new User()
            .setLogin("user1")
            .setAccountStatus(UserAccountStatus.ACTIVE)
            .setAccountDeletionCancelToken("token-123");
        when(userRepository.findByAccountDeletionCancelToken("token-123")).thenReturn(Optional.of(user));

        AccountDeletionServiceImpl service = new AccountDeletionServiceImpl(
            userRepository,
            activeSessionService,
            emailService,
            properties,
            CLOCK
        );

        service.cancelByToken("token-123");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void restoreIfPendingDeletion_restoresOnLogin() {
        UserRepository userRepository = mock(UserRepository.class);
        ActiveSessionService activeSessionService = mock(ActiveSessionService.class);
        AccountDeletionEmailService emailService = mock(AccountDeletionEmailService.class);
        AccountDeletionProperties properties = new AccountDeletionProperties();

        User user = new User()
            .setLogin("user1")
            .setAccountStatus(UserAccountStatus.PENDING_DELETION)
            .setAccountDeletionCancelToken("token-123");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AccountDeletionServiceImpl service = new AccountDeletionServiceImpl(
            userRepository,
            activeSessionService,
            emailService,
            properties,
            CLOCK
        );

        assertTrue(service.restoreIfPendingDeletion(user));
        assertEquals(UserAccountStatus.ACTIVE, user.getAccountStatus());
        assertEquals("token-123", user.getAccountDeletionCancelToken());
    }
}
