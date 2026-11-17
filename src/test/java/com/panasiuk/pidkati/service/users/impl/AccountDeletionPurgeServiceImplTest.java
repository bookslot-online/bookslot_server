package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.email.EmailVerificationChallengeRepository;
import com.panasiuk.pidkati.repository.phone.PhoneVerificationChallengeRepository;
import com.panasiuk.pidkati.repository.security.MfaChallengeRepository;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.users.UserDeliveryAddressBookRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.*;

@SuppressWarnings("null")
class AccountDeletionPurgeServiceImplTest {

    private UserRepository userRepository;
    private ActiveSessionService activeSessionService;
    private UserDeliveryAddressBookRepository deliveryAddressBookRepository;
    private ShopOrderRepository shopOrderRepository;
    private EmailVerificationChallengeRepository emailVerificationChallengeRepository;
    private PhoneVerificationChallengeRepository phoneVerificationChallengeRepository;
    private MfaChallengeRepository mfaChallengeRepository;
    private com.panasiuk.pidkati.service.shop.ShopCustomerFeedbackService shopCustomerFeedbackService;
    private AvailabilityCheckCache availabilityCheckCache;
    private AccountDeletionPurgeServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        activeSessionService = mock(ActiveSessionService.class);
        deliveryAddressBookRepository = mock(UserDeliveryAddressBookRepository.class);
        shopOrderRepository = mock(ShopOrderRepository.class);
        emailVerificationChallengeRepository = mock(EmailVerificationChallengeRepository.class);
        phoneVerificationChallengeRepository = mock(PhoneVerificationChallengeRepository.class);
        mfaChallengeRepository = mock(MfaChallengeRepository.class);
        shopCustomerFeedbackService = mock(com.panasiuk.pidkati.service.shop.ShopCustomerFeedbackService.class);
        availabilityCheckCache = mock(AvailabilityCheckCache.class);
        service = new AccountDeletionPurgeServiceImpl(
            userRepository,
            activeSessionService,
            deliveryAddressBookRepository,
            shopOrderRepository,
            emailVerificationChallengeRepository,
            phoneVerificationChallengeRepository,
            mfaChallengeRepository,
            shopCustomerFeedbackService,
            availabilityCheckCache
        );
    }

    @Test
    void purgePermanently_deletesCustomerOrdersForRegularUser() {
        User user = new User().setLogin("user1").setRoles(List.of("USER"));
        when(shopOrderRepository.deleteByCustomerUserLogin("user1")).thenReturn(2L);
        when(deliveryAddressBookRepository.existsById("user1")).thenReturn(true);

        service.purgePermanently(user);

        verify(activeSessionService).deleteAllSessions("user1");
        verify(shopOrderRepository).deleteByCustomerUserLogin("user1");
        verify(deliveryAddressBookRepository).deleteById("user1");
        verify(availabilityCheckCache).evictUser(user);
        verify(userRepository).deleteById("user1");
        verify(shopCustomerFeedbackService).anonymizeForDeletedUser("user1");
    }

    @Test
    void purgePermanently_preservesOrdersForStaffRoles() {
        User courier = new User().setLogin("courier1").setRoles(List.of("USER", "COURIER"));

        service.purgePermanently(courier);

        verify(shopOrderRepository, never()).deleteByCustomerUserLogin(anyString());
        verify(userRepository).deleteById("courier1");
    }
}
