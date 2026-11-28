package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotSubscription;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface BookslotSubscriptionRepository extends MongoRepository<BookslotSubscription, String> {
    Optional<BookslotSubscription> findByWorkspaceId(String workspaceId);
}
