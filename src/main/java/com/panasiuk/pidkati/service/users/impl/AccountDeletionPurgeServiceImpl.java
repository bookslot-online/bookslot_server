package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.email.EmailVerificationChallengeRepository;
import com.panasiuk.pidkati.repository.phone.PhoneVerificationChallengeRepository;
import com.panasiuk.pidkati.repository.security.MfaChallengeRepository;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.users.UserDeliveryAddressBookRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.users.AccountDeletionPurgeService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AccountDeletionPurgeServiceImpl implements AccountDeletionPurgeService {

    private static final String ROLE_USER = "USER";

    private final UserRepository userRepository;
    private final ActiveSessionService activeSessionService;
    private final UserDeliveryAddressBookRepository deliveryAddressBookRepository;
    private final ShopOrderRepository shopOrderRepository;
    private final EmailVerificationChallengeRepository emailVerificationChallengeRepository;
    private final PhoneVerificationChallengeRepository phoneVerificationChallengeRepository;
    private final MfaChallengeRepository mfaChallengeRepository;
    private final com.panasiuk.pidkati.service.shop.ShopCustomerFeedbackService shopCustomerFeedbackService;
    private final AvailabilityCheckCache availabilityCheckCache;

    @Override
    @Transactional
    public void purgePermanently(User user) {
        if (user == null || StringUtils.isBlank(user.getLogin())) {
            throw new IllegalArgumentException("User login is required");
        }

        String login = user.getLogin();
        activeSessionService.deleteAllSessions(login);

        long deletedOrders = 0;
        if (isRegularUserOnly(user)) {
            deletedOrders = shopOrderRepository.deleteByCustomerUserLogin(login);
        }

        if (deliveryAddressBookRepository.existsById(login)) {
            deliveryAddressBookRepository.deleteById(login);
        }

        emailVerificationChallengeRepository.deleteByUserLogin(login);
        phoneVerificationChallengeRepository.deleteByUserLogin(login);
        mfaChallengeRepository.deleteByLogin(login);
        shopCustomerFeedbackService.anonymizeForDeletedUser(login);

        availabilityCheckCache.evictUser(user);
        userRepository.deleteById(login);

        log.info(
            "Purged account {}: {} customer order(s) removed, operational references and product reviews preserved",
            login,
            deletedOrders
        );
    }

    private boolean isRegularUserOnly(User user) {
        List<String> roles = user.getRoles();
        return roles != null && roles.size() == 1 && ROLE_USER.equals(roles.getFirst());
    }
}
