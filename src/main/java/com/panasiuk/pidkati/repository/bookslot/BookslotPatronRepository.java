package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPatron;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface BookslotPatronRepository extends MongoRepository<BookslotPatron, String> {
    List<BookslotPatron> findByWorkspaceIdOrderByFamilyNameAscGivenNameAsc(String workspaceId);

    Optional<BookslotPatron> findByWorkspaceIdAndPhoneE164(String workspaceId, String phoneE164);

    void deleteByWorkspaceId(String workspaceId);
}