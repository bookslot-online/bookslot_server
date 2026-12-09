package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotSecurityAuditEvent;
import com.panasiuk.pidkati.repository.bookslot.BookslotSecurityAuditRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
public class BookslotSecurityAuditService {

    public static final int MAX_DELETES_PER_HOUR = 30;

    private final BookslotSecurityAuditRepository repo;
    private final KeyedHourlyRateLimiter limiter;
    private final Clock clock;

    public BookslotSecurityAuditService(BookslotSecurityAuditRepository repo, Clock clock) {
        this(repo, new KeyedHourlyRateLimiter(clock, MAX_DELETES_PER_HOUR), clock);
    }

    BookslotSecurityAuditService(BookslotSecurityAuditRepository repo, KeyedHourlyRateLimiter limiter) {
        this(repo, limiter, Clock.systemUTC());
    }

    private BookslotSecurityAuditService(
            BookslotSecurityAuditRepository repo, KeyedHourlyRateLimiter limiter, Clock clock) {
        this.repo = repo;
        this.limiter = limiter;
        this.clock = clock;
    }

    public void recordDelete(String actorLogin, String clientIp, String action, String resourceType,
                             String resourceId, String workspaceId, String snapshotJson) {
        limiter.check(actorLogin);
        repo.save(new BookslotSecurityAuditEvent()
                .setAt(Instant.now(clock))
                .setActorLogin(actorLogin)
                .setClientIp(clientIp)
                .setAction(action)
                .setResourceType(resourceType)
                .setResourceId(resourceId)
                .setWorkspaceId(workspaceId)
                .setSnapshotJson(snapshotJson));
    }
}
