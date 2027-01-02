package com.panasiuk.pidkati.common.utils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Service for device identification and user agent parsing.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Validated
public interface DeviceUtils {

    /**
     * Generate a unique device ID from request headers.
     * Uses a combination of User-Agent and Accept-Language for fingerprinting.
     */
    @NotBlank
    String generateDeviceId(@NotNull HttpServletRequest request);

    /**
     * Parse device information from User-Agent header.
     * Returns a human-readable string like "Chrome 120 on Windows 10".
     */
    @NotBlank
    String parseDeviceInfo(@NotNull HttpServletRequest request);

    /**
     * Get client IP address from request.
     */
    @NotBlank
    String getClientIpAddress(@NotNull HttpServletRequest request);
}
