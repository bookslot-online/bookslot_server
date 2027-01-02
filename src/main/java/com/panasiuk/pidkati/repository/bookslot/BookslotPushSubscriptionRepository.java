package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPushSubscription;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface BookslotPushSubscriptionRepository extends MongoRepository<BookslotPushSubscription, String> {

    boolean existsByUserIdAndWorkspaceId(String userId, String workspaceId);

    boolean existsByWorkspaceId(String workspaceId);

    List<BookslotPushSubscription> findByUserIdAndWorkspaceId(String userId, String workspaceId);

    List<BookslotPushSubscription> findByWorkspaceId(String workspaceId);

    Optional<BookslotPushSubscription> findByEndpoint(String endpoint);

    void deleteByWorkspaceId(String workspaceId);
}
