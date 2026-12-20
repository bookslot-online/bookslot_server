package com.panasiuk.pidkati.security.mfa;

import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.security.SalonAdminRoles;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

@Component
@ConditionalOnBean(JwtTokenService.class)
public class MfaRequiredForSalonAdminFilter extends OncePerRequestFilter {

    public static final String ERROR_CODE = "MFA_REQUIRED";

    private final UserRepository userRepository;

    public MfaRequiredForSalonAdminFilter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        String path = servletPath(request);
        if (!requiresSalonAdminMfa(path)) {
            filterChain.doFilter(request, response);
            return;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null
                || !auth.isAuthenticated()
                || auth instanceof AnonymousAuthenticationToken
                || auth.getName() == null) {
            filterChain.doFilter(request, response);
            return;
        }
        Optional<User> userOpt = userRepository.findById(auth.getName());
        if (userOpt.isEmpty() || !SalonAdminRoles.requiresPrivilegedStepUp(userOpt.get())) {
            filterChain.doFilter(request, response);
            return;
        }
        if (mfaEnabled(userOpt.get())) {
            filterChain.doFilter(request, response);
            return;
        }
        response.setStatus(403);
        response.setContentType("application/json");
        response.getWriter().write(
            "{\"error\":\"MFA_REQUIRED\",\"errorCode\":\"MFA_REQUIRED\","
                + "\"message\":\"Multi-factor authentication is required\"}"
        );
    }

    static boolean requiresSalonAdminMfa(String path) {
        if (path == null) {
            return false;
        }
        if (isMfaEnrollmentPath(path)) {
            return false;
        }
        if (path.startsWith("/api/v1/bookslot/public/")) {
            return false;
        }
        if (path.startsWith("/api/v1/bookslot/platform/")) {
            return false;
        }
        return path.startsWith("/api/v1/bookslot/");
    }

    static boolean isMfaEnrollmentPath(String path) {
        return path.startsWith("/api/v1/mfa/");
    }

    private static boolean mfaEnabled(User user) {
        UserMfaSettings mfa = user.getMfa();
        return mfa != null && mfa.isEnabled() && mfa.getMethod() != null;
    }

    private static String servletPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        if (uri != null && ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            return uri.substring(ctx.length());
        }
        return uri == null ? "" : uri;
    }
}
