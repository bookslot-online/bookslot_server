package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookslotWorkspaceRepository extends MongoRepository<BookslotWorkspace, String> {
    Optional<BookslotWorkspace> findByHostLabel(String hostLabel);
    Optional<BookslotWorkspace> findByHostLabelAndPublishedTrue(String hostLabel);
    boolean existsByHostLabel(String hostLabel);
    List<BookslotWorkspace> findByClaimStatusIn(Collection<String> statuses);

    List<BookslotWorkspace> findByOwnerUserId(String ownerUserId);
}