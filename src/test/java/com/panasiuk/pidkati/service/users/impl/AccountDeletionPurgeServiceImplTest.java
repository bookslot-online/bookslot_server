package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.model.bookslot.BookslotClaimStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotPatronRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotPortfolioAssetRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotPushSubscriptionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotSubscriptionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTranslationJobRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceClaimRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceSettingsRepository;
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
import org.mockito.InOrder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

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
    private BookslotWorkspaceRepository workspaceRepository;
    private BookslotTreatmentRepository treatmentRepository;
    private BookslotReservationRepository reservationRepository;
    private BookslotPatronRepository patronRepository;
    private BookslotPortfolioAssetRepository portfolioAssetRepository;
    private BookslotWorkspaceSettingsRepository workspaceSettingsRepository;
    private BookslotPushSubscriptionRepository pushSubscriptionRepository;
    private BookslotSubscriptionRepository subscriptionRepository;
    private BookslotWorkspaceClaimRepository workspaceClaimRepository;
    private BookslotTranslationJobRepository translationJobRepository;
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
        workspaceRepository = mock(BookslotWorkspaceRepository.class);
        treatmentRepository = mock(BookslotTreatmentRepository.class);
        reservationRepository = mock(BookslotReservationRepository.class);
        patronRepository = mock(BookslotPatronRepository.class);
        portfolioAssetRepository = mock(BookslotPortfolioAssetRepository.class);
        workspaceSettingsRepository = mock(BookslotWorkspaceSettingsRepository.class);
        pushSubscriptionRepository = mock(BookslotPushSubscriptionRepository.class);
        subscriptionRepository = mock(BookslotSubscriptionRepository.class);
        workspaceClaimRepository = mock(BookslotWorkspaceClaimRepository.class);
        translationJobRepository = mock(BookslotTranslationJobRepository.class);
        when(workspaceRepository.findByOwnerUserId(anyString())).thenReturn(List.of());
        service = new AccountDeletionPurgeServiceImpl(
            userRepository,
            activeSessionService,
            deliveryAddressBookRepository,
            shopOrderRepository,
            emailVerificationChallengeRepository,
            phoneVerificationChallengeRepository,
            mfaChallengeRepository,
            shopCustomerFeedbackService,
            availabilityCheckCache,
            workspaceRepository,
            treatmentRepository,
            reservationRepository,
            patronRepository,
            portfolioAssetRepository,
            workspaceSettingsRepository,
            pushSubscriptionRepository,
            subscriptionRepository,
            workspaceClaimRepository,
            translationJobRepository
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

    @Test
    void purgePermanently_deletesOwnedBookslotWorkspaceChildrenThenWorkspace() {
        User user = new User().setLogin("owner1").setRoles(List.of("USER"));
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws_x").setOwnerUserId("owner1");
        when(workspaceRepository.findByOwnerUserId("owner1")).thenReturn(List.of(workspace));

        service.purgePermanently(user);

        InOrder order = inOrder(
            treatmentRepository,
            reservationRepository,
            patronRepository,
            portfolioAssetRepository,
            workspaceSettingsRepository,
            pushSubscriptionRepository,
            subscriptionRepository,
            workspaceClaimRepository,
            translationJobRepository,
            workspaceRepository,
            userRepository
        );
        order.verify(treatmentRepository).deleteByWorkspaceId("ws_x");
        order.verify(reservationRepository).deleteByWorkspaceId("ws_x");
        order.verify(patronRepository).deleteByWorkspaceId("ws_x");
        order.verify(portfolioAssetRepository).deleteByWorkspaceId("ws_x");
        order.verify(workspaceSettingsRepository).deleteByWorkspaceId("ws_x");
        order.verify(pushSubscriptionRepository).deleteByWorkspaceId("ws_x");
        order.verify(subscriptionRepository).deleteByWorkspaceId("ws_x");
        order.verify(workspaceClaimRepository).deleteByWorkspaceId("ws_x");
        order.verify(translationJobRepository).deleteByWorkspaceId("ws_x");
        order.verify(workspaceRepository).deleteById("ws_x");
        order.verify(userRepository).deleteById("owner1");
    }

    @Test
    void purgePermanently_deletesWorkspaceBoundOnlyByParametersWorkspaceId() {
        User user = new User()
            .setLogin("owner1")
            .setRoles(List.of("USER"))
            .setParameters(Map.of("workspaceId", "ws_x"));
        when(workspaceRepository.findByOwnerUserId("owner1")).thenReturn(List.of());
        BookslotWorkspace legacyUnowned = new BookslotWorkspace().setId("ws_x");
        when(workspaceRepository.findById("ws_x")).thenReturn(Optional.of(legacyUnowned));

        service.purgePermanently(user);

        verify(reservationRepository).deleteByWorkspaceId("ws_x");
        verify(patronRepository).deleteByWorkspaceId("ws_x");
        verify(workspaceRepository).deleteById("ws_x");
    }

    @Test
    void purgePermanently_skipsParameterWorkspaceOwnedBySomeoneElse() {
        User user = new User()
            .setLogin("owner1")
            .setRoles(List.of("USER"))
            .setParameters(Map.of("workspaceId", "ws_x"));
        when(workspaceRepository.findByOwnerUserId("owner1")).thenReturn(List.of());
        BookslotWorkspace otherOwners = new BookslotWorkspace()
            .setId("ws_x")
            .setOwnerUserId("other");
        when(workspaceRepository.findById("ws_x")).thenReturn(Optional.of(otherOwners));

        service.purgePermanently(user);

        verify(reservationRepository, never()).deleteByWorkspaceId("ws_x");
        verify(workspaceRepository, never()).deleteById("ws_x");
    }

    @Test
    void purgePermanently_skipsParameterBoundUnclaimedWorkspace() {
        User user = new User()
            .setLogin("owner1")
            .setRoles(List.of("USER"))
            .setParameters(Map.of("workspaceId", "ws_x"));
        when(workspaceRepository.findByOwnerUserId("owner1")).thenReturn(List.of());
        BookslotWorkspace unclaimed = new BookslotWorkspace()
            .setId("ws_x")
            .setClaimStatus(BookslotClaimStatus.UNCLAIMED);
        when(workspaceRepository.findById("ws_x")).thenReturn(Optional.of(unclaimed));

        service.purgePermanently(user);

        verify(reservationRepository, never()).deleteByWorkspaceId("ws_x");
        verify(workspaceRepository, never()).deleteById("ws_x");
    }
}
