package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.dto.users.ActiveSessionDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Service for session management operations via HTTP.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Validated
public interface SessionManagementService {

    /**
     * Get all active sessions for a user with current session marked.
     */
    @NotNull
    List<ActiveSessionDTO> getActiveSessions(@NotBlank String userId, @NotNull HttpServletRequest request);

    /**
     * Delete a specific session by device ID.
     */
    void deleteSession(@NotBlank String userId, @NotBlank String deviceId);

    /**
     * Delete all sessions for a user.
     */
    void deleteAllSessions(@NotBlank String userId);

    /**
     * Update last activity for the current session.
     * @throws IllegalArgumentException if deviceId cannot be extracted from JWT token
     */
    void updateActivity(@NotBlank String userId, @NotNull HttpServletRequest request);
}

