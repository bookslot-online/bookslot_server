package com.panasiuk.pidkati.security.jwt;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.users.UserAccountStatus;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.security.auth.AuthCookieService;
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
    private final AuthCookieService authCookieService;

    public JwtAuthenticationFilter(
            JwtTokenService jwtTokenService,
            UserRepository userRepository,
            ActiveSessionService activeSessionService,
            AuthCookieService authCookieService) {
        this.jwtTokenService = jwtTokenService;
        this.userRepository = userRepository;
        this.activeSessionService = activeSessionService;
        this.authCookieService = authCookieService;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain) throws ServletException, IOException {

        String token = resolveAccessToken(request);
        if (token != null && jwtTokenService.isValid(token)) {
            String login = jwtTokenService.getLogin(token);
            if (login != null) {
                Optional<User> userOpt = userRepository.findById(login);
                if (userOpt.isPresent() && isAuthenticationAllowed(userOpt.get())) {
                    User user = userOpt.get();
                    if (!isRequestAllowedDuringOnboarding(request, user)) {
                        chain.doFilter(request, response);
                        return;
                    }
                    String deviceId = jwtTokenService.getDeviceId(token);
                    if (deviceId != null && !deviceId.isBlank()) {
                        boolean sessionExists = false;
                        try {
                            sessionExists = activeSessionService.sessionExists(login, deviceId);
                        } catch (Exception e) {
                            log.warn("System error checking session existence for user {} device {}: {} - skipping authentication",
                                    login, deviceId, e.getMessage());
                            chain.doFilter(request, response);
                            return;
                        }
                        if (!sessionExists) {
                            log.info("Session missing for user {} device {} - skipping authentication", login, deviceId);
                            chain.doFilter(request, response);
                            return;
                        }
                    }

                    List<String> roles = user.getRoles() == null ? List.of() : user.getRoles();
                    List<GrantedAuthority> authorities = roles.stream()
                            .filter(r -> r != null && !r.isBlank())
                            .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
                            .map(SimpleGrantedAuthority::new)
                            .collect(Collectors.toList());

                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(login, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                }
            }
        }
        chain.doFilter(request, response);
    }

    private String resolveAccessToken(HttpServletRequest request) {
        String cookieToken = authCookieService.read(request);
        if (cookieToken != null && !cookieToken.isBlank()) {
            return cookieToken;
        }
        String auth = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (auth != null && auth.startsWith("Bearer ")) {
            String bearer = auth.substring(7).trim();
            return bearer.isEmpty() ? null : bearer;
        }
        return null;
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
        return path != null && path.startsWith("/api/v1/bookslot/");
    }
}
