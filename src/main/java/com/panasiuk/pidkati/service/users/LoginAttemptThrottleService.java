package com.panasiuk.pidkati.service.users;

import jakarta.servlet.http.HttpServletRequest;

public interface LoginAttemptThrottleService {

    void assertAllowed(HttpServletRequest request);

    void recordFailure(HttpServletRequest request);

    void clearOnSuccess(HttpServletRequest request);
}
