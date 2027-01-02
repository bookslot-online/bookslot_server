package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PortfolioAssetPublicDto;
import com.panasiuk.pidkati.dto.bookslot.StorefrontPublicDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentPublicDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspacePublicDto;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceSettings;
import com.panasiuk.pidkati.repository.bookslot.BookslotPortfolioAssetRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceSettingsRepository;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BookslotStorefrontService {

    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotPortfolioAssetRepository portfolioRepository;
    private final BookslotWorkspaceSettingsRepository settingsRepository;
    private final BookslotBillingService billingService;
    private final BookslotClaimService claimService;

    public WorkspacePublicDto workspaceByHost(String hostLabel) {
        return workspaceRepository.findByHostLabelAndPublishedTrue(hostLabel)
                .map(this::toPublicDto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }

    public StorefrontPublicDto storefront(String workspaceId) {
        var workspace = workspaceRepository.findById(workspaceId)
                .filter(w -> w.isPublished())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));

        List<TreatmentPublicDto> treatments = mapTreatments(workspace);

        List<PortfolioAssetPublicDto> portfolio = portfolioRepository
                .findByWorkspaceIdAndPublishedTrueOrderBySortIndexAsc(workspaceId)
                .stream()
                .map(PortfolioAssetPublicDto::fromEntity)
                .toList();

        int bookingLeadDays = settingsRepository.findById(workspaceId)
                .map(s -> BookslotWorkspaceSettings.resolveLeadDays(s.getBookingLeadDays()))
                .orElse(BookslotWorkspaceSettings.DEFAULT_BOOKING_LEAD_DAYS);

        return new StorefrontPublicDto()
                .setWorkspace(toPublicDto(workspace))
                .setTreatments(treatments)
                .setPortfolio(portfolio)
                .setBookingLeadDays(bookingLeadDays);
    }

    public List<TreatmentPublicDto> treatments(String workspaceId) {
        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId)
                .filter(BookslotWorkspace::isPublished)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
        return mapTreatments(workspace);
    }

    private WorkspacePublicDto toPublicDto(BookslotWorkspace workspace) {
        WorkspacePublicDto dto = WorkspacePublicDto.fromEntity(workspace)
                .setBookingsEnabled(billingService.bookingsEnabled(workspace.getId()));
        claimService.attachPublicClaim(workspace, dto);
        return dto;
    }

    private List<TreatmentPublicDto> mapTreatments(BookslotWorkspace workspace) {
        String defaultCurrency = BookslotCurrency.sanitizeOrDefault(workspace.getDefaultCurrency());
        return treatmentRepository.findByWorkspaceIdAndPublishedTrueOrderBySortIndexAsc(workspace.getId()).stream()
                .map(t -> TreatmentPublicDto.fromEntity(t, defaultCurrency))
                .toList();
    }
}