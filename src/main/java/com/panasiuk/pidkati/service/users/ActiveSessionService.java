package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.ActiveSession;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Service for managing active user sessions with Redis caching.
 * Uses hybrid approach: MongoDB as source of truth, Redis as fast cache.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Validated
public interface ActiveSessionService {

    /**
     * Get maximum allowed concurrent sessions for a subscription plan.
     */
    int getMaxSessions(String subscription);

    /**
     * Count active sessions for a user (checks Redis first, falls back to MongoDB).
     */
    long countActiveSessions(@NotBlank String userId);

    /**
     * Get all active sessions for a user.
     */
    @NotNull
    List<ActiveSession> getActiveSessions(@NotBlank String userId);

    /**
     * Create or update a session.
     */
    @NotNull
    ActiveSession createOrUpdateSession(
            @NotBlank String userId,
            @NotBlank String deviceId,
            String deviceInfo,
            String userAgent,
            String ipAddress);

    /**
     * Update last activity timestamp for a session.
     */
    void updateLastActivity(@NotBlank String userId, @NotBlank String deviceId);

    /**
     * Delete a specific session.
     */
    void deleteSession(@NotBlank String userId, @NotBlank String deviceId);

    /**
     * Delete all sessions for a user.
     */
    void deleteAllSessions(@NotBlank String userId);

    /**
     * Check if user has reached session limit.
     */
    boolean hasReachedLimit(@NotBlank String userId, String subscription);

    /**
     * Check if a session exists for the given user and device.
     * @return true if session exists and is active, false otherwise
     */
    boolean sessionExists(@NotBlank String userId, @NotBlank String deviceId);
}
