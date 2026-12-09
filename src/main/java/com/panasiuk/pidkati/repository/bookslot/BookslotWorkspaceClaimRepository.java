package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceClaim;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface BookslotWorkspaceClaimRepository extends MongoRepository<BookslotWorkspaceClaim, String> {
    Optional<BookslotWorkspaceClaim> findByTokenHash(String tokenHash);

    List<BookslotWorkspaceClaim> findByWorkspaceIdAndConsumedAtIsNullOrderByExpiresAtDesc(String workspaceId);

    void deleteByWorkspaceId(String workspaceId);
}
