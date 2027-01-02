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
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BookslotWorkspaceContentsPurge {

    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotReservationRepository reservationRepository;
    private final BookslotPatronRepository patronRepository;
    private final BookslotPortfolioAssetRepository portfolioAssetRepository;
    private final BookslotWorkspaceSettingsRepository workspaceSettingsRepository;
    private final BookslotPushSubscriptionRepository pushSubscriptionRepository;
    private final BookslotSubscriptionRepository subscriptionRepository;
    private final BookslotWorkspaceClaimRepository workspaceClaimRepository;
    private final BookslotTranslationJobRepository translationJobRepository;
    private final BookslotSlotOccupancyRepository occupancyRepository;
    private final BookslotCalendarConnectionRepository calendarConnectionRepository;
    private final BookslotWorkspaceRepository workspaceRepository;

    public void purge(String workspaceId) {
        if (StringUtils.isBlank(workspaceId)) {
            return;
        }
        treatmentRepository.deleteByWorkspaceId(workspaceId);
        reservationRepository.deleteByWorkspaceId(workspaceId);
        patronRepository.deleteByWorkspaceId(workspaceId);
        portfolioAssetRepository.deleteByWorkspaceId(workspaceId);
        workspaceSettingsRepository.deleteByWorkspaceId(workspaceId);
        pushSubscriptionRepository.deleteByWorkspaceId(workspaceId);
        subscriptionRepository.deleteByWorkspaceId(workspaceId);
        workspaceClaimRepository.deleteByWorkspaceId(workspaceId);
        translationJobRepository.deleteByWorkspaceId(workspaceId);
        occupancyRepository.deleteByWorkspaceId(workspaceId);
        calendarConnectionRepository.deleteById(workspaceId);
        workspaceRepository.deleteById(workspaceId);
    }
}
