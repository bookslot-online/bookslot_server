package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotPatronRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotPortfolioAssetRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotPushSubscriptionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotSlotOccupancyRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotSubscriptionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTranslationJobRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceClaimRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceSettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class BookslotWorkspaceContentsPurgeTest {

    private BookslotTreatmentRepository treatmentRepository;
    private BookslotReservationRepository reservationRepository;
    private BookslotPatronRepository patronRepository;
    private BookslotPortfolioAssetRepository portfolioAssetRepository;
    private BookslotWorkspaceSettingsRepository workspaceSettingsRepository;
    private BookslotPushSubscriptionRepository pushSubscriptionRepository;
    private BookslotSubscriptionRepository subscriptionRepository;
    private BookslotWorkspaceClaimRepository workspaceClaimRepository;
    private BookslotTranslationJobRepository translationJobRepository;
    private BookslotSlotOccupancyRepository occupancyRepository;
    private BookslotCalendarConnectionRepository calendarConnectionRepository;
    private BookslotWorkspaceRepository workspaceRepository;
    private BookslotWorkspaceContentsPurge purge;

    @BeforeEach
    void setUp() {
        treatmentRepository = mock(BookslotTreatmentRepository.class);
        reservationRepository = mock(BookslotReservationRepository.class);
        patronRepository = mock(BookslotPatronRepository.class);
        portfolioAssetRepository = mock(BookslotPortfolioAssetRepository.class);
        workspaceSettingsRepository = mock(BookslotWorkspaceSettingsRepository.class);
        pushSubscriptionRepository = mock(BookslotPushSubscriptionRepository.class);
        subscriptionRepository = mock(BookslotSubscriptionRepository.class);
        workspaceClaimRepository = mock(BookslotWorkspaceClaimRepository.class);
        translationJobRepository = mock(BookslotTranslationJobRepository.class);
        occupancyRepository = mock(BookslotSlotOccupancyRepository.class);
        calendarConnectionRepository = mock(BookslotCalendarConnectionRepository.class);
        workspaceRepository = mock(BookslotWorkspaceRepository.class);
        purge = new BookslotWorkspaceContentsPurge(
                treatmentRepository,
                reservationRepository,
                patronRepository,
                portfolioAssetRepository,
                workspaceSettingsRepository,
                pushSubscriptionRepository,
                subscriptionRepository,
                workspaceClaimRepository,
                translationJobRepository,
                occupancyRepository,
                calendarConnectionRepository,
                workspaceRepository);
    }

    @Test
    void purge_deletesChildrenThenWorkspace() {
        purge.purge("ws_stacy");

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
                occupancyRepository,
                calendarConnectionRepository,
                workspaceRepository);
        order.verify(treatmentRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(reservationRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(patronRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(portfolioAssetRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(workspaceSettingsRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(pushSubscriptionRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(subscriptionRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(workspaceClaimRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(translationJobRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(occupancyRepository).deleteByWorkspaceId("ws_stacy");
        order.verify(calendarConnectionRepository).deleteById("ws_stacy");
        order.verify(workspaceRepository).deleteById("ws_stacy");
    }

    @Test
    void purge_ignoresBlankId() {
        purge.purge("  ");
        verify(workspaceRepository, never()).deleteById("  ");
    }
}
