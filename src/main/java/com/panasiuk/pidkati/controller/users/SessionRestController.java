package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.dto.users.ActiveSessionDTO;
import com.panasiuk.pidkati.security.auth.AuthCookieService;
import com.panasiuk.pidkati.service.users.SessionManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for managing user sessions.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users/sessions")
@CrossOrigin(origins = "http://localhost:3000", allowCredentials = "true")
public class SessionRestController {

    private final SessionManagementService sessionManagementService;
    private final AuthCookieService authCookieService;

    /**
     * Get all active sessions for the current user.
     */
    @GetMapping
    public ResponseEntity<List<ActiveSessionDTO>> getActiveSessions(
            Authentication authentication,
            HttpServletRequest request) {
        
        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401).build();
        }

        String userId = authentication.getName();
        List<ActiveSessionDTO> sessions = sessionManagementService.getActiveSessions(userId, request);
        return ResponseEntity.ok(sessions);
    }

    /**
     * Delete a specific session by device ID.
     */
    @DeleteMapping("/{deviceId}")
    public ResponseEntity<Void> deleteSession(
            @PathVariable String deviceId,
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {
        authCookieService.clear(request, response);
        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401).build();
        }

        String userId = authentication.getName();
        sessionManagementService.deleteSession(userId, deviceId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Delete all sessions for the current user (logout from all devices).
     */
    @DeleteMapping
    public ResponseEntity<Void> deleteAllSessions(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {
        authCookieService.clear(request, response);
        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401).build();
        }

        String userId = authentication.getName();
        sessionManagementService.deleteAllSessions(userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Update last activity for the current session.
     */
    @PostMapping("/activity")
    public ResponseEntity<Void> updateActivity(
            Authentication authentication,
            HttpServletRequest request) {
        
        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401).build();
        }

        String userId = authentication.getName();
        
        try {
            sessionManagementService.updateActivity(userId, request);
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(400).build();
        }
    }
}

