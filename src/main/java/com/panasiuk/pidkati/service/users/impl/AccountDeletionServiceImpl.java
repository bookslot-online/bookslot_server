package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.config.users.AccountDeletionProperties;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.users.UserAccountStatus;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.AccountDeletionEmailService;
import com.panasiuk.pidkati.service.users.AccountDeletionService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountDeletionServiceImpl implements AccountDeletionService {

    private final UserRepository userRepository;
    private final ActiveSessionService activeSessionService;
    private final AccountDeletionEmailService accountDeletionEmailService;
    private final AccountDeletionProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public void requestDeletion(String login, String frontendOrigin) {
        User user = userRepository.findById(login)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (isPendingDeletion(user)) {
            return;
        }

        String token = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now(clock);

        user.setAccountStatus(UserAccountStatus.PENDING_DELETION);
        user.setAccountDeletionRequestedAt(now);
        user.setAccountDeletionScheduledAt(now.plusDays(properties.getGracePeriodDays()));
        user.setAccountDeletionCancelToken(token);
        userRepository.save(user);

        activeSessionService.deleteAllSessions(login);
        accountDeletionEmailService.sendDeletionRequested(user, token, frontendOrigin);
    }

    @Override
    @Transactional
    public void cancelByToken(String token) {
        if (StringUtils.isBlank(token)) {
            throw new IllegalArgumentException("Token is required");
        }
        User user = userRepository.findByAccountDeletionCancelToken(token.trim())
            .orElseThrow(() -> new IllegalArgumentException("Invalid or expired cancellation link"));
        if (!isPendingDeletion(user)) {
            return;
        }
        restoreAccount(user);
    }

    @Override
    @Transactional
    public boolean restoreIfPendingDeletion(User user) {
        if (!isPendingDeletion(user)) {
            return false;
        }
        restoreAccount(user);
        return true;
    }

    @Override
    public boolean isPendingDeletion(User user) {
        return user != null && user.getAccountStatus() == UserAccountStatus.PENDING_DELETION;
    }

    private void restoreAccount(User user) {
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user.setAccountDeletionRequestedAt(null);
        user.setAccountDeletionScheduledAt(null);
        userRepository.save(user);
    }
}
