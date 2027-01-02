package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPortfolioAsset;
import com.panasiuk.pidkati.repository.bookslot.BookslotPortfolioAssetRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotAdminPortfolioServiceTest {

    @Mock
    private BookslotPortfolioAssetRepository portfolioRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private BookslotSecurityAuditService auditService;

    private BookslotAdminPortfolioService service;

    @BeforeEach
    void setUp() {
        service = new BookslotAdminPortfolioService(
                portfolioRepository,
                workspaceRepository,
                workspaceGuard,
                auditService);
    }

    @Test
    void delete_skipsRepositoryWhenWorkspaceForbidden() {
        BookslotPortfolioAsset existing = new BookslotPortfolioAsset().setId("t1").setWorkspaceId("ws_other");
        when(portfolioRepository.findById("t1")).thenReturn(Optional.of(existing));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "workspace_forbidden"))
                .when(workspaceGuard).assertCanAccessWorkspace("ws_other");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.delete("t1"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(portfolioRepository, never()).deleteById("t1");
    }
}
