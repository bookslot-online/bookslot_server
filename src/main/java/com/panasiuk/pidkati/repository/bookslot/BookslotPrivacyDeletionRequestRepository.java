package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPrivacyDeletionRequest;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BookslotPrivacyDeletionRequestRepository extends MongoRepository<BookslotPrivacyDeletionRequest, String> {
}
