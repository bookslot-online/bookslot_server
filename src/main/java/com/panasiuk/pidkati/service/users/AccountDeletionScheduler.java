package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.users.UserAccountStatus;
import com.panasiuk.pidkati.repository.users.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class AccountDeletionScheduler {

    private final UserRepository userRepository;
    private final AccountDeletionPurgeService accountDeletionPurgeService;
    private final Clock clock;

    @Scheduled(cron = "0 30 3 * * ?")
    @Transactional
    public void purgeExpiredAccounts() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<User> expired = userRepository
            .findByAccountStatusAndAccountDeletionScheduledAtBefore(UserAccountStatus.PENDING_DELETION, now);

        if (expired.isEmpty()) {
            return;
        }

        log.info("Permanently deleting {} account(s) past deletion grace period", expired.size());
        for (User user : expired) {
            accountDeletionPurgeService.purgePermanently(user);
        }
    }
}
