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
import com.panasiuk.pidkati.service.users.AccountDeletionPurgeService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotReservationRepository reservationRepository;
    private final BookslotPatronRepository patronRepository;
    private final BookslotPortfolioAssetRepository portfolioAssetRepository;
    private final BookslotWorkspaceSettingsRepository workspaceSettingsRepository;
    private final BookslotPushSubscriptionRepository pushSubscriptionRepository;
    private final BookslotSubscriptionRepository subscriptionRepository;
    private final BookslotWorkspaceClaimRepository workspaceClaimRepository;
    private final BookslotTranslationJobRepository translationJobRepository;

    @Override
    @Transactional
    public void purgePermanently(User user) {
        if (user == null || StringUtils.isBlank(user.getLogin())) {
            throw new IllegalArgumentException("User login is required");
        }

        String login = user.getLogin();
        purgeOwnedBookslotWorkspaces(user);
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

    private void purgeOwnedBookslotWorkspaces(User user) {
        Set<String> workspaceIds = new LinkedHashSet<>();
        List<BookslotWorkspace> owned = workspaceRepository.findByOwnerUserId(user.getLogin());
        if (owned != null) {
            for (BookslotWorkspace workspace : owned) {
                if (workspace != null && StringUtils.isNotBlank(workspace.getId())) {
                    workspaceIds.add(workspace.getId());
                }
            }
        }
        for (String parameterWorkspaceId : workspaceIdsFromUserParameters(user)) {
            if (mayPurgeParameterBoundWorkspace(parameterWorkspaceId, user.getLogin())) {
                workspaceIds.add(parameterWorkspaceId);
            }
        }
        for (String workspaceId : workspaceIds) {
            treatmentRepository.deleteByWorkspaceId(workspaceId);
            reservationRepository.deleteByWorkspaceId(workspaceId);
            patronRepository.deleteByWorkspaceId(workspaceId);
            portfolioAssetRepository.deleteByWorkspaceId(workspaceId);
            workspaceSettingsRepository.deleteByWorkspaceId(workspaceId);
            pushSubscriptionRepository.deleteByWorkspaceId(workspaceId);
            subscriptionRepository.deleteByWorkspaceId(workspaceId);
            workspaceClaimRepository.deleteByWorkspaceId(workspaceId);
            translationJobRepository.deleteByWorkspaceId(workspaceId);
            workspaceRepository.deleteById(workspaceId);
        }
    }

    private boolean mayPurgeParameterBoundWorkspace(String workspaceId, String login) {
        Optional<BookslotWorkspace> found = workspaceRepository.findById(workspaceId);
        if (found.isEmpty()) {
            return false;
        }
        BookslotWorkspace workspace = found.get();
        if (BookslotClaimStatus.isUnclaimed(workspace.getClaimStatus())) {
            return false;
        }
        String ownerUserId = workspace.getOwnerUserId();
        return StringUtils.isBlank(ownerUserId) || login.equals(ownerUserId);
    }

    private static List<String> workspaceIdsFromUserParameters(User user) {
        Map<String, Object> params = user.getParameters();
        if (params == null || params.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        addWorkspaceId(ids, params.get("workspaceId"));
        addWorkspaceId(ids, params.get("bookslotWorkspaceId"));
        return List.copyOf(ids);
    }

    private static void addWorkspaceId(Set<String> ids, Object value) {
        if (value == null) {
            return;
        }
        String id = String.valueOf(value).trim();
        if (StringUtils.isNotBlank(id)) {
            ids.add(id);
        }
    }

    private boolean isRegularUserOnly(User user) {
        List<String> roles = user.getRoles();
        return roles != null && roles.size() == 1 && ROLE_USER.equals(roles.getFirst());
    }
}
