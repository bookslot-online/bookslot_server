package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PortfolioAssetAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPortfolioAsset;
import com.panasiuk.pidkati.repository.bookslot.BookslotPortfolioAssetRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotAdminPortfolioService {

    private final BookslotPortfolioAssetRepository portfolioRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotSecurityAuditService auditService;

    public List<PortfolioAssetAdminDto> list(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return portfolioRepository.findByWorkspaceIdOrderBySortIndexAsc(workspaceId).stream()
                .map(PortfolioAssetAdminDto::fromEntity)
                .toList();
    }

    public PortfolioAssetAdminDto create(PortfolioAssetAdminDto dto) {
        if (dto.getWorkspaceId() == null || dto.getWorkspaceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        workspaceGuard.assertCanAccessWorkspace(dto.getWorkspaceId());
        ensureWorkspaceExists(dto.getWorkspaceId());
        if (dto.getId() == null || dto.getId().isBlank()) {
            dto.setId("pf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        }
        BookslotPortfolioAsset saved = portfolioRepository.save(dto.toEntity());
        return PortfolioAssetAdminDto.fromEntity(saved);
    }

    public PortfolioAssetAdminDto replace(String id, PortfolioAssetAdminDto dto) {
        if (!id.equals(dto.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id_mismatch");
        }
        BookslotPortfolioAsset existing = portfolioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "portfolio_not_found"));
        workspaceGuard.assertCanAccessWorkspace(existing.getWorkspaceId());
        if (!existing.getWorkspaceId().equals(dto.getWorkspaceId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_immutable");
        }
        return PortfolioAssetAdminDto.fromEntity(portfolioRepository.save(dto.toEntity()));
    }

    public void delete(String id) {
        BookslotPortfolioAsset existing = portfolioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "portfolio_not_found"));
        workspaceGuard.assertCanAccessWorkspace(existing.getWorkspaceId());
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", id);
        snapshot.put("workspaceId", existing.getWorkspaceId());
        snapshot.put("path", existing.getAssetPath());
        auditService.recordDelete(
                workspaceGuard.requireCurrentUser().getLogin(),
                "unknown",
                "DELETE_PORTFOLIO",
                "portfolio",
                id,
                existing.getWorkspaceId(),
                BookslotSecurityAuditService.compactSnapshot(snapshot));
        portfolioRepository.deleteById(id);
    }

    private void ensureWorkspaceExists(String workspaceId) {
        workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }
}