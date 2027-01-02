package com.panasiuk.pidkati.security.jwt;

import com.panasiuk.pidkati.model.users.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Service for JWT token operations.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Validated
public interface JwtTokenService {

    /**
     * Generate access token for user without device ID.
     */
    @NotBlank
    String generateAccessToken(@NotNull User user);

    /**
     * Generate access token for user with device ID.
     */
    @NotBlank
    String generateAccessToken(@NotNull User user, String deviceId);

    /**
     * Validate JWT token.
     */
    boolean isValid(@NotBlank String token);

    /**
     * Extract login (subject) from JWT token.
     */
    @NotBlank
    String getLogin(@NotBlank String token);

    /**
     * Extract roles from JWT token.
     */
    @NotNull
    List<String> getRoles(@NotBlank String token);

    /**
     * Extract device ID from JWT token.
     * @return device ID or null if not present
     */
    String getDeviceId(@NotBlank String token);
}
