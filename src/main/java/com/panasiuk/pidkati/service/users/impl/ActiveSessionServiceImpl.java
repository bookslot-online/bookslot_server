package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.model.users.ActiveSession;
import com.panasiuk.pidkati.repository.users.ActiveSessionRepository;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementation of active session service.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Slf4j
@Service
public class ActiveSessionServiceImpl implements ActiveSessionService {

    private static final String REDIS_KEY_PREFIX = "session:";
    private static final String REDIS_USER_SESSIONS_KEY_PREFIX = "user:sessions:";
    private static final Duration REDIS_TTL = Duration.ofDays(30);
    private static final int UNLIMITED_SESSIONS = Integer.MAX_VALUE;

    private final ActiveSessionRepository sessionRepository;
    private final ObjectMapper objectMapper;
    private final RedisTemplate<String, String> redisTemplate;

    public ActiveSessionServiceImpl(
            ActiveSessionRepository sessionRepository,
            ObjectMapper objectMapper,
            @Autowired(required = false) RedisTemplate<String, String> redisTemplate) {
        this.sessionRepository = sessionRepository;
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public int getMaxSessions(String subscription) {
        return UNLIMITED_SESSIONS;
    }

    @Override
    public long countActiveSessions(String userId) {
        // Try Redis first (if available)
        if (redisTemplate != null) {
            try {
                String redisKey = REDIS_USER_SESSIONS_KEY_PREFIX + userId;
                Set<String> deviceIds = redisTemplate.opsForSet().members(redisKey);

                if (deviceIds != null && !deviceIds.isEmpty()) {
                    // Filter out expired sessions
                    long activeCount = deviceIds.stream()
                        .map(deviceId -> getSessionFromRedis(userId, deviceId))
                        .filter(Optional::isPresent)
                        .count();

                    if (activeCount > 0) {
                        return activeCount;
                    }
                }

                // Redis empty or expired, sync from MongoDB
                return syncSessionsFromMongoToRedis(userId);
            } catch (DataAccessException e) {
                log.warn("Redis connection failed, falling back to MongoDB: {}", e.getMessage());
            } catch (RuntimeException e) {
                log.warn("Redis unavailable, falling back to MongoDB: {}", e.getMessage());
            }
        }
        
        // Redis not available or failed, use MongoDB only
        List<ActiveSession> sessions = sessionRepository.findByUserIdOrderByLastActivityDesc(userId);
        return sessions.stream()
            .filter(ActiveSession::isActive)
            .count();
    }

    @Override
    public List<ActiveSession> getActiveSessions(String userId) {
        // Try Redis first (if available)
        if (redisTemplate != null) {
            try {
                String redisKey = REDIS_USER_SESSIONS_KEY_PREFIX + userId;
                Set<String> deviceIds = redisTemplate.opsForSet().members(redisKey);

                if (deviceIds != null && !deviceIds.isEmpty()) {
                    List<ActiveSession> sessions = deviceIds.stream()
                        .map(deviceId -> getSessionFromRedis(userId, deviceId))
                        .filter(Optional::isPresent)
                        .map(Optional::get)
                        .collect(Collectors.toList());

                    if (!sessions.isEmpty()) {
                        return sessions;
                    }
                }

                // Redis empty, sync from MongoDB
                syncSessionsFromMongoToRedis(userId);
                return sessionRepository.findByUserIdOrderByLastActivityDesc(userId);
            } catch (DataAccessException e) {
                log.warn("Redis connection failed, falling back to MongoDB: {}", e.getMessage());
            } catch (RuntimeException e) {
                log.warn("Redis unavailable, falling back to MongoDB: {}", e.getMessage());
            }
        }
        
        // Redis not available or failed, use MongoDB only
        return sessionRepository.findByUserIdOrderByLastActivityDesc(userId).stream()
            .filter(ActiveSession::isActive)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ActiveSession createOrUpdateSession(
            String userId,
            String deviceId,
            String deviceInfo,
            String userAgent,
            String ipAddress) {
        
        Optional<ActiveSession> existingOpt = sessionRepository.findByUserIdAndDeviceId(userId, deviceId);
        LocalDateTime now = LocalDateTime.now();

        ActiveSession session;
        if (existingOpt.isPresent()) {
            // Update existing session
            session = existingOpt.get();
            session.setLastActivity(now);
            if (deviceInfo != null) session.setDeviceInfo(deviceInfo);
            if (userAgent != null) session.setUserAgent(userAgent);
            if (ipAddress != null) session.setIpAddress(ipAddress);
        } else {
            // Create new session
            session = new ActiveSession()
                .setUserId(userId)
                .setDeviceId(deviceId)
                .setDeviceInfo(deviceInfo != null ? deviceInfo : "Unknown Device")
                .setUserAgent(userAgent)
                .setIpAddress(ipAddress)
                .setCreatedAt(now)
                .setLastActivity(now);
        }

        session = sessionRepository.save(session);
        
        // Update Redis cache
        saveSessionToRedis(session);
        addDeviceToUserSessionsSet(userId, deviceId);

        return session;
    }

    @Override
    @Transactional
    public void updateLastActivity(String userId, String deviceId) {
        Optional<ActiveSession> sessionOpt = sessionRepository.findByUserIdAndDeviceId(userId, deviceId);
        if (sessionOpt.isPresent()) {
            ActiveSession session = sessionOpt.get();
            session.setLastActivity(LocalDateTime.now());
            sessionRepository.save(session);
            saveSessionToRedis(session);
        }
    }

    @Override
    @Transactional
    public void deleteSession(String userId, String deviceId) {
        sessionRepository.deleteByUserIdAndDeviceId(userId, deviceId);
        removeSessionFromRedis(userId, deviceId);
    }

    @Override
    @Transactional
    public void deleteAllSessions(String userId) {
        sessionRepository.deleteByUserId(userId);
        removeAllSessionsFromRedis(userId);
    }

    @Override
    public boolean hasReachedLimit(String userId, String subscription) {
        int maxSessions = getMaxSessions(subscription);
        
        // FREE plan has unlimited sessions - never reached limit
        if (maxSessions == UNLIMITED_SESSIONS) {
            return false;
        }
        
        long currentSessions = countActiveSessions(userId);
        return currentSessions >= maxSessions;
    }

    @Override
    public boolean sessionExists(String userId, String deviceId) {
        if (userId == null || userId.isBlank() || deviceId == null || deviceId.isBlank()) {
            log.debug("sessionExists called with null/blank userId or deviceId");
            return false;
        }
        
        // Try Redis first (if available)
        if (redisTemplate != null) {
            try {
                Optional<ActiveSession> sessionOpt = getSessionFromRedis(userId, deviceId);
                if (sessionOpt.isPresent()) {
                    log.debug("Session found in Redis for user {} device {}", userId, deviceId);
                    return true;
                }
            } catch (DataAccessException e) {
                log.debug("Redis connection failed, falling back to MongoDB: {}", e.getMessage());
            } catch (RuntimeException e) {
                log.debug("Redis unavailable, falling back to MongoDB: {}", e.getMessage());
            }
        }
        
        // Redis not available or session not found in Redis, check MongoDB
        try {
            Optional<ActiveSession> sessionOpt = sessionRepository.findByUserIdAndDeviceId(userId, deviceId);
            if (sessionOpt.isPresent()) {
                ActiveSession session = sessionOpt.get();
                // Check if session is active (not older than 30 days)
                boolean isActive = session.isActive();
                if (isActive) {
                    log.debug("Session found in MongoDB and is active for user {} device {}", userId, deviceId);
                    // Optionally sync to Redis for faster future lookups
                    if (redisTemplate != null) {
                        try {
                            saveSessionToRedis(session);
                        } catch (Exception e) {
                            log.debug("Failed to sync session to Redis: {}", e.getMessage());
                        }
                    }
                    return true;
                } else {
                    log.debug("Session found in MongoDB but is inactive (expired) for user {} device {}", userId, deviceId);
                }
            } else {
                log.debug("Session not found in MongoDB for user {} device {}", userId, deviceId);
            }
        } catch (Exception e) {
            log.warn("Error checking session existence in MongoDB for user {} device {}: {}", userId, deviceId, e.getMessage());
        }
        
        return false;
    }

    // ========== Private Redis Helper Methods ==========

    private void saveSessionToRedis(ActiveSession session) {
        if (redisTemplate == null) return;
        
        try {
            String key = REDIS_KEY_PREFIX + session.getUserId() + ":" + session.getDeviceId();
            String value = objectMapper.writeValueAsString(session);
            redisTemplate.opsForValue().set(key, value, REDIS_TTL);
        } catch (JsonProcessingException e) {
            log.warn("Failed to save session to Redis (JSON error): {}", e.getMessage());
        } catch (DataAccessException e) {
            log.debug("Redis connection failed, skipping cache update: {}", e.getMessage());
        } catch (RuntimeException e) {
            log.debug("Redis unavailable, skipping cache update: {}", e.getMessage());
        }
    }

    private Optional<ActiveSession> getSessionFromRedis(String userId, String deviceId) {
        if (redisTemplate == null) return Optional.empty();
        
        try {
            String key = REDIS_KEY_PREFIX + userId + ":" + deviceId;
            String value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                ActiveSession session = objectMapper.readValue(value, ActiveSession.class);
                // Check if session is still active
                if (session.isActive()) {
                    return Optional.of(session);
                } else {
                    // Session expired, remove from Redis
                    redisTemplate.delete(key);
                    return Optional.empty();
                }
            }
        } catch (JsonProcessingException e) {
            log.warn("Failed to read session from Redis (JSON error): {}", e.getMessage());
        } catch (DataAccessException e) {
            log.debug("Redis connection failed, skipping cache read: {}", e.getMessage());
        } catch (RuntimeException e) {
            log.debug("Redis unavailable, skipping cache read: {}", e.getMessage());
        }
        return Optional.empty();
    }

    private void addDeviceToUserSessionsSet(String userId, String deviceId) {
        if (redisTemplate == null) return;
        
        try {
            String key = REDIS_USER_SESSIONS_KEY_PREFIX + userId;
            redisTemplate.opsForSet().add(key, deviceId);
            redisTemplate.expire(key, REDIS_TTL);
        } catch (DataAccessException e) {
            log.debug("Redis connection failed, skipping cache update: {}", e.getMessage());
        } catch (RuntimeException e) {
            log.debug("Redis unavailable, skipping cache update: {}", e.getMessage());
        }
    }

    private void removeSessionFromRedis(String userId, String deviceId) {
        if (redisTemplate == null) return;
        
        try {
            String sessionKey = REDIS_KEY_PREFIX + userId + ":" + deviceId;
            String userSessionsKey = REDIS_USER_SESSIONS_KEY_PREFIX + userId;
            redisTemplate.delete(sessionKey);
            redisTemplate.opsForSet().remove(userSessionsKey, deviceId);
        } catch (DataAccessException e) {
            log.debug("Redis connection failed, skipping cache deletion: {}", e.getMessage());
        } catch (RuntimeException e) {
            log.debug("Redis unavailable, skipping cache deletion: {}", e.getMessage());
        }
    }

    private void removeAllSessionsFromRedis(String userId) {
        if (redisTemplate == null) return;
        
        try {
            String userSessionsKey = REDIS_USER_SESSIONS_KEY_PREFIX + userId;
            Set<String> deviceIds = redisTemplate.opsForSet().members(userSessionsKey);
            if (deviceIds != null) {
                deviceIds.forEach(deviceId -> {
                    String sessionKey = REDIS_KEY_PREFIX + userId + ":" + deviceId;
                    redisTemplate.delete(sessionKey);
                });
            }
            redisTemplate.delete(userSessionsKey);
        } catch (DataAccessException e) {
            log.debug("Redis connection failed, skipping cache deletion: {}", e.getMessage());
        } catch (RuntimeException e) {
            log.debug("Redis unavailable, skipping cache deletion: {}", e.getMessage());
        }
    }

    private long syncSessionsFromMongoToRedis(String userId) {
        List<ActiveSession> sessions = sessionRepository.findByUserIdOrderByLastActivityDesc(userId);
        
        // Filter active sessions (not older than 30 days)
        List<ActiveSession> activeSessions = sessions.stream()
            .filter(ActiveSession::isActive)
            .collect(Collectors.toList());

        // Try to save to Redis (will silently fail if Redis is unavailable)
        try {
            activeSessions.forEach(this::saveSessionToRedis);
            activeSessions.forEach(session -> addDeviceToUserSessionsSet(userId, session.getDeviceId()));
        } catch (DataAccessException e) {
            log.debug("Redis connection failed during sync, using MongoDB only: {}", e.getMessage());
        } catch (RuntimeException e) {
            log.debug("Redis unavailable during sync, using MongoDB only: {}", e.getMessage());
        }

        return activeSessions.size();
    }
}

