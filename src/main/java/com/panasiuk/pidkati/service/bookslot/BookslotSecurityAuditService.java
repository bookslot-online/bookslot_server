package com.panasiuk.pidkati.service.bookslot;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.panasiuk.pidkati.model.bookslot.BookslotSecurityAuditEvent;
import com.panasiuk.pidkati.repository.bookslot.BookslotSecurityAuditRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

@Service
public class BookslotSecurityAuditService {

    public static final int MAX_DELETES_PER_HOUR = 30;

    private static final ObjectMapper SNAPSHOTS = new ObjectMapper()
            .findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final BookslotSecurityAuditRepository repo;
    private final KeyedHourlyRateLimiter limiter;
    private final Clock clock;

    @Autowired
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

    public static String compactSnapshot(Map<String, ?> fields) {
        try {
            return SNAPSHOTS.writeValueAsString(fields);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("audit_snapshot_failed", e);
        }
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
