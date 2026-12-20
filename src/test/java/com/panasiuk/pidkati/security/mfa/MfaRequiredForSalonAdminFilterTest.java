package com.panasiuk.pidkati.security.mfa;

import com.panasiuk.pidkati.model.security.MfaMethod;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MfaRequiredForSalonAdminFilterTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private HttpServletRequest request;
    @Mock
    private HttpServletResponse response;
    @Mock
    private FilterChain chain;

    private MfaRequiredForSalonAdminFilter filter;
    private StringWriter body;

    @BeforeEach
    void setUp() throws Exception {
        filter = new MfaRequiredForSalonAdminFilter(userRepository);
        body = new StringWriter();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void salonOwnerWithoutMfa_onBookslotAdmin_returns403MfaRequired() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/v1/bookslot/admin/workspaces");
        when(request.getContextPath()).thenReturn("");
        authenticate("owner");
        when(userRepository.findById("owner")).thenReturn(Optional.of(
            new User().setLogin("owner").setRoles(List.of("SALON_OWNER"))
        ));
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(request, response);
        verify(response).setStatus(403);
        assertTrue(body.toString().contains("MFA_REQUIRED"));
    }

    @Test
    void salonOwnerWithMfaEnabled_continues() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/v1/bookslot/admin/workspaces");
        when(request.getContextPath()).thenReturn("");
        authenticate("owner");
        when(userRepository.findById("owner")).thenReturn(Optional.of(
            new User()
                .setLogin("owner")
                .setRoles(List.of("SALON_OWNER"))
                .setMfa(new UserMfaSettings().setEnabled(true).setMethod(MfaMethod.TOTP))
        ));

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).setStatus(403);
    }

    @Test
    void mfaEnrollmentPath_isExcluded() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/v1/mfa/status");
        when(request.getContextPath()).thenReturn("");
        authenticate("owner");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(userRepository, never()).findById("owner");
    }

    @Test
    void platformWorkspaceQueue_isExcluded() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/v1/bookslot/platform/workspaces");
        when(request.getContextPath()).thenReturn("");
        authenticate("owner");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(userRepository, never()).findById("owner");
    }

    @Test
    void publicBookslotPath_isExcluded() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/v1/bookslot/public/availability");
        when(request.getContextPath()).thenReturn("");
        authenticate("owner");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    void regularUser_onBookslotAdmin_continues() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/v1/bookslot/admin/workspaces");
        when(request.getContextPath()).thenReturn("");
        authenticate("patron");
        when(userRepository.findById("patron")).thenReturn(Optional.of(
            new User().setLogin("patron").setRoles(List.of("USER"))
        ));

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    private static void authenticate(String login) {
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(login, null, List.of())
        );
    }
}
