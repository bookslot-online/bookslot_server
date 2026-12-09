package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotTranslationJob;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BookslotTranslationJobRepository extends MongoRepository<BookslotTranslationJob, String> {
    /** Jobs are stored with {@code id = workspaceId}. */
    default void deleteByWorkspaceId(String workspaceId) {
        deleteById(workspaceId);
    }
}
