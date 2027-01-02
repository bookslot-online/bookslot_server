package com.panasiuk.pidkati.repository.users;

import com.panasiuk.pidkati.model.users.ActiveSession;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for managing active user sessions.
 */
public interface ActiveSessionRepository extends MongoRepository<ActiveSession, String> {

    /**
     * Find all active sessions for a user, ordered by last activity descending.
     */
    List<ActiveSession> findByUserIdOrderByLastActivityDesc(String userId);

    /**
     * Find a specific session by user ID and device ID.
     */
    Optional<ActiveSession> findByUserIdAndDeviceId(String userId, String deviceId);

    /**
     * Count active sessions for a user.
     */
    long countByUserId(String userId);

    /**
     * Delete all sessions for a user.
     */
    void deleteByUserId(String userId);

    /**
     * Delete a specific session by user ID and device ID.
     */
    void deleteByUserIdAndDeviceId(String userId, String deviceId);

    /**
     * Check if a session exists for user and device.
     */
    boolean existsByUserIdAndDeviceId(String userId, String deviceId);
}

