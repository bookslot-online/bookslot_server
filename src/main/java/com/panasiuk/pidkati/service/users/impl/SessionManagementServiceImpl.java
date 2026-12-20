package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.dto.users.ActiveSessionDTO;
import com.panasiuk.pidkati.model.users.ActiveSession;
import com.panasiuk.pidkati.security.auth.AuthCookieService;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.SessionManagementService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Implementation of session management service.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Service
@RequiredArgsConstructor
public class SessionManagementServiceImpl implements SessionManagementService {

    private final ActiveSessionService sessionService;
    private final JwtTokenService jwtTokenService;
    private final DeviceUtils deviceUtils;
    private final AuthCookieService authCookieService;

    @Override
    public List<ActiveSessionDTO> getActiveSessions(String userId, HttpServletRequest request) {
        String currentDeviceId = extractDeviceId(request);
        List<ActiveSession> sessions = sessionService.getActiveSessions(userId);
        return sessions.stream()
            .map(s -> ActiveSessionDTO.from(s, currentDeviceId))
            .collect(Collectors.toList());
    }

    @Override
    public void deleteSession(String userId, String deviceId) {
        sessionService.deleteSession(userId, deviceId);
    }

    @Override
    public void deleteAllSessions(String userId) {
        sessionService.deleteAllSessions(userId);
    }

    @Override
    public void updateActivity(String userId, HttpServletRequest request) {
        String deviceId = extractDeviceIdFromToken(request);
        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException("Device ID cannot be extracted from JWT token");
        }
        sessionService.updateLastActivity(userId, deviceId);
    }

    /**
     * Extract device ID from JWT token.
     * @return device ID or null if cannot be extracted
     */
    private String extractDeviceIdFromToken(HttpServletRequest request) {
        String token = authCookieService.read(request);
        if (token == null || token.isBlank()) {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7).trim();
            }
        }
        if (token == null || token.isBlank()) {
            return null;
        }
        return jwtTokenService.getDeviceId(token);
    }

    /**
     * Extract device ID from request (from JWT token or generate from request as fallback).
     * Used for identifying current session in getActiveSessions.
     * @return device ID (from token or generated)
     */
    private String extractDeviceId(HttpServletRequest request) {
        String deviceId = extractDeviceIdFromToken(request);
        if (deviceId != null && !deviceId.isBlank()) {
            return deviceId;
        }
        // Fallback: generate from request (for old tokens without deviceId)
        return deviceUtils.generateDeviceId(request);
    }
}

