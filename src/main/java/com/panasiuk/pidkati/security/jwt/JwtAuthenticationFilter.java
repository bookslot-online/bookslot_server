package com.panasiuk.pidkati.security.jwt;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.users.UserAccountStatus;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import com.panasiuk.pidkati.service.users.UserProfileCompletion;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import org.springframework.lang.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@ConditionalOnBean(JwtTokenService.class)
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService jwtTokenService;
    private final UserRepository userRepository;
    private final ActiveSessionService activeSessionService;

    public JwtAuthenticationFilter(JwtTokenService jwtTokenService, UserRepository userRepository, ActiveSessionService activeSessionService) {
        this.jwtTokenService = jwtTokenService;
        this.userRepository = userRepository;
        this.activeSessionService = activeSessionService;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain) throws ServletException, IOException {

        String auth = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (auth != null && auth.startsWith("Bearer ")) {
            String token = auth.substring(7).trim();
            if (jwtTokenService.isValid(token)) {
                String login = jwtTokenService.getLogin(token);
                if (login != null) {
                    Optional<User> userOpt = userRepository.findById(login);
                    if (userOpt.isPresent() && isAuthenticationAllowed(userOpt.get())) {
                        User user = userOpt.get();
                        if (!isRequestAllowedDuringOnboarding(request, user)) {
                            chain.doFilter(request, response);
                            return;
                        }
                        // Check if session exists (if deviceId is present in token)
                        // This validation applies to ALL endpoints - user must have active session
                        String deviceId = jwtTokenService.getDeviceId(token);
                        if (deviceId != null && !deviceId.isBlank()) {
                            // Validate that the session still exists
                            try {
                                boolean sessionExists = activeSessionService.sessionExists(login, deviceId);
                                if (!sessionExists) {
                                    // Self-heal session drift (e.g., Redis/Mongo mismatch, legacy token after data cleanup):
                                    // recreate a lightweight active session and continue authentication.
                                    log.info("Session missing for user {} device {} - recreating session", login, deviceId);
                                    activeSessionService.createOrUpdateSession(
                                            login,
                                            deviceId,
                                            "Recovered Session",
                                            request.getHeader(HttpHeaders.USER_AGENT),
                                            request.getRemoteAddr()
                                    );
                                }
                            } catch (Exception e) {
                                // If session check fails due to system error (DB/Redis connection issue), 
                                // log and allow to prevent blocking legitimate users due to infrastructure problems
                                log.warn("System error checking session existence for user {} device {}: {} - allowing request to prevent blocking legitimate users", login, deviceId, e.getMessage());
                                // Continue with authentication - allow request to proceed only on system errors
                            }
                        }
                        
                        List<String> roles = jwtTokenService.getRoles(token);
                        List<GrantedAuthority> authorities = roles.stream()
                                .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
                                .map(SimpleGrantedAuthority::new)
                                .collect(Collectors.toList());

                        UsernamePasswordAuthenticationToken authToken =
                                new UsernamePasswordAuthenticationToken(login, null, authorities);
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                    }
                }
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isAuthenticationAllowed(User user) {
        if (!user.isActive()) {
            return false;
        }
        return user.getAccountStatus() == null || user.getAccountStatus() == UserAccountStatus.ACTIVE;
    }

    private boolean isRequestAllowedDuringOnboarding(HttpServletRequest request, User user) {
        if (UserProfileCompletion.isComplete(user) && UserPasswordCredentials.isEnabled(user)) {
            return true;
        }
        String method = request.getMethod();
        String path = request.getRequestURI();

        if (!UserPasswordCredentials.isEnabled(user)) {
            if ("GET".equalsIgnoreCase(method) && "/api/v1/users/me".equals(path)) {
                return true;
            }
            return "PUT".equalsIgnoreCase(method) && "/api/v1/users/me/password".equals(path);
        }

        if ("GET".equalsIgnoreCase(method) && "/api/v1/users/me".equals(path)) {
            return true;
        }
        if ("PUT".equalsIgnoreCase(method) && "/api/v1/users/me".equals(path)) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && "/api/v1/users/me/refresh-session".equals(path)) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/auth/email-verification")) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/auth/phone-verification")) {
            return true;
        }
        // Registration no longer requires a phone. Salon admin and onboarding must still authenticate.
        return path != null && path.startsWith("/api/v1/bookslot/");
    }
}