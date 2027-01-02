package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.LoginRequestDTO;
import com.panasiuk.pidkati.dto.users.RegisterRequestDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

import java.util.Map;

/**
 * Service for authentication operations.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Validated
public interface AuthService {

    /**
     * Check if login and email are available.
     */
    Map<String, Boolean> checkAvailability(String login, String email, String phone, String excludeLogin);

    /**
     * Register a new user.
     * <p>
     * The {@link jakarta.servlet.http.HttpServletRequest} is passed so that
     * device information can be captured and an active session can be created
     * immediately after successful registration.
     *
     * @return AuthResponse with accessToken and user on success, or error code if registration failed
     */
    @NotNull
    AuthResponseDTO register(
            @NotNull RegisterRequestDTO req,
            @NotNull jakarta.servlet.http.HttpServletRequest request
    );

    /**
     * Login user and handle session management.
     * @return AuthResponse on success, SessionLimitResponse if limit exceeded, or null if authentication failed
     */
    Object login(@NotNull LoginRequestDTO req, @NotNull HttpServletRequest request);
}

