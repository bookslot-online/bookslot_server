package com.panasiuk.pidkati.service.users;

import jakarta.servlet.http.HttpServletRequest;

public interface LoginAttemptThrottleService {

    /**
     * Temporary lock is per login identifier (email / phone / username) AND client IP —
     * never a single lock for every user behind the same address.
     */
    void assertAllowed(HttpServletRequest request, String identifier);

    int failedAttempts(HttpServletRequest request, String identifier);

    void recordFailure(HttpServletRequest request, String identifier);

    void clearOnSuccess(HttpServletRequest request, String identifier);
}
