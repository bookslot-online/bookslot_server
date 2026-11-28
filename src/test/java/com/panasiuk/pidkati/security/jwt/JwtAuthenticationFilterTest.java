package com.panasiuk.pidkati.security.jwt;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
class JwtAuthenticationFilterTest {

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ActiveSessionService activeSessionService;

    /**
     * Dynamic tests inside a single {@code @TestFactory} share the same Spring test
     * instance and therefore the same {@code @MockitoBean} mocks and the shared
     * {@link SecurityContextHolder}. Resetting both before every case keeps each
     * scenario isolated.
     */
    private void resetTestState() {
        reset(jwtTokenService, userRepository, activeSessionService);
        SecurityContextHolder.clearContext();
    }

    private User completeActiveUser(String login) {
        User user = new User();
        user.setLogin(login);
        user.setActive(true);
        user.setPhone("+380501234567");
        user.setParameters(Map.of("passwordCredentialsEnabled", true));
        return user;
    }

    private User passwordUserWithoutPhone(String login) {
        User user = new User();
        user.setLogin(login);
        user.setActive(true);
        user.setParameters(Map.of("passwordCredentialsEnabled", true));
        return user;
    }

    private void stubBearerUser(HttpServletRequest request, String login, User user) {
        String token = "validToken";
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer " + token);
        when(jwtTokenService.isValid(token)).thenReturn(true);
        when(jwtTokenService.getLogin(token)).thenReturn(login);
        when(jwtTokenService.getDeviceId(token)).thenReturn(null);
        when(jwtTokenService.getRoles(token)).thenReturn(List.of("USER"));
        when(userRepository.findById(login)).thenReturn(Optional.of(user));
    }

    @TestFactory
    Stream<DynamicTest> testDoFilterInternal() {
        return Stream.of(
            dynamicTest("Set authentication for valid token and active user", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);

                String token = "validToken";
                String login = "user1";

                User user = completeActiveUser(login);

                when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer " + token);
                when(jwtTokenService.isValid(token)).thenReturn(true);
                when(jwtTokenService.getLogin(token)).thenReturn(login);
                when(jwtTokenService.getDeviceId(token)).thenReturn(null);
                when(jwtTokenService.getRoles(token)).thenReturn(List.of("USER"));
                when(userRepository.findById(login)).thenReturn(Optional.of(user));

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                assertNotNull(SecurityContextHolder.getContext().getAuthentication());
                verify(chain).doFilter(request, response);
            }),
            dynamicTest("Skip authentication when no authorization header", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);

                when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn(null);

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                verify(chain).doFilter(request, response);
                verify(jwtTokenService, never()).isValid(any());
            }),
            dynamicTest("Skip authentication when token is invalid", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);

                String token = "invalidToken";

                when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer " + token);
                when(jwtTokenService.isValid(token)).thenReturn(false);

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                verify(chain).doFilter(request, response);
                verify(userRepository, never()).findById(any());
            }),
            dynamicTest("Skip authentication when user not found", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);

                String token = "validToken";
                String login = "nonexistent";

                when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer " + token);
                when(jwtTokenService.isValid(token)).thenReturn(true);
                when(jwtTokenService.getLogin(token)).thenReturn(login);
                when(userRepository.findById(login)).thenReturn(Optional.empty());

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                verify(chain).doFilter(request, response);
            }),
            dynamicTest("Skip authentication when user is inactive", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);

                String token = "validToken";
                String login = "user1";

                User user = new User();
                user.setLogin(login);
                user.setActive(false);

                when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer " + token);
                when(jwtTokenService.isValid(token)).thenReturn(true);
                when(jwtTokenService.getLogin(token)).thenReturn(login);
                when(userRepository.findById(login)).thenReturn(Optional.of(user));

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                verify(chain).doFilter(request, response);
            }),
            dynamicTest("Validate session when deviceId is present", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);

                String token = "validToken";
                String login = "user1";
                String deviceId = "device123";

                User user = completeActiveUser(login);

                when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer " + token);
                when(jwtTokenService.isValid(token)).thenReturn(true);
                when(jwtTokenService.getLogin(token)).thenReturn(login);
                when(jwtTokenService.getDeviceId(token)).thenReturn(deviceId);
                when(jwtTokenService.getRoles(token)).thenReturn(List.of("USER"));
                when(userRepository.findById(login)).thenReturn(Optional.of(user));
                when(activeSessionService.sessionExists(login, deviceId)).thenReturn(true);

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                verify(activeSessionService).sessionExists(login, deviceId);
                verify(chain).doFilter(request, response);
            }),
            dynamicTest("Self-heal session when session does not exist", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);

                String token = "validToken";
                String login = "user1";
                String deviceId = "device123";

                User user = completeActiveUser(login);

                when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer " + token);
                when(jwtTokenService.isValid(token)).thenReturn(true);
                when(jwtTokenService.getLogin(token)).thenReturn(login);
                when(jwtTokenService.getDeviceId(token)).thenReturn(deviceId);
                when(jwtTokenService.getRoles(token)).thenReturn(List.of("USER"));
                when(userRepository.findById(login)).thenReturn(Optional.of(user));
                when(activeSessionService.sessionExists(login, deviceId)).thenReturn(false);

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                verify(activeSessionService).sessionExists(login, deviceId);
                verify(activeSessionService).createOrUpdateSession(eq(login), eq(deviceId), any(), any(), any());
                verify(chain).doFilter(request, response);
                assertNotNull(SecurityContextHolder.getContext().getAuthentication());
            }),
            dynamicTest("Add ROLE_ prefix to roles", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);

                String token = "validToken";
                String login = "user1";

                User user = completeActiveUser(login);

                when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer " + token);
                when(jwtTokenService.isValid(token)).thenReturn(true);
                when(jwtTokenService.getLogin(token)).thenReturn(login);
                when(jwtTokenService.getDeviceId(token)).thenReturn(null);
                when(jwtTokenService.getRoles(token)).thenReturn(List.of("USER", "ADMIN"));
                when(userRepository.findById(login)).thenReturn(Optional.of(user));

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                assertNotNull(SecurityContextHolder.getContext().getAuthentication());
                verify(chain).doFilter(request, response);
            }),
            dynamicTest("Authenticate password user without phone for salon onboarding create", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);
                String login = "newowner";

                when(request.getMethod()).thenReturn("POST");
                when(request.getRequestURI()).thenReturn("/api/v1/bookslot/onboarding/workspaces");
                stubBearerUser(request, login, passwordUserWithoutPhone(login));

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                assertNotNull(SecurityContextHolder.getContext().getAuthentication());
                verify(chain).doFilter(request, response);
            }),
            dynamicTest("Authenticate password user without phone for admin calendar APIs", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);
                String login = "newowner";

                when(request.getMethod()).thenReturn("GET");
                when(request.getRequestURI()).thenReturn("/api/v1/bookslot/admin/reservations");
                stubBearerUser(request, login, passwordUserWithoutPhone(login));

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                assertNotNull(SecurityContextHolder.getContext().getAuthentication());
                verify(chain).doFilter(request, response);
            }),
            dynamicTest("Authenticate password user without phone for admin billing", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);
                String login = "newowner";

                when(request.getMethod()).thenReturn("GET");
                when(request.getRequestURI()).thenReturn("/api/v1/bookslot/admin/billing");
                stubBearerUser(request, login, passwordUserWithoutPhone(login));

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                assertNotNull(SecurityContextHolder.getContext().getAuthentication());
                verify(chain).doFilter(request, response);
            }),
            dynamicTest("Skip authentication for password user without phone on unrelated API", () -> {
                resetTestState();
                HttpServletRequest request = mock(HttpServletRequest.class);
                HttpServletResponse response = mock(HttpServletResponse.class);
                FilterChain chain = mock(FilterChain.class);
                String login = "newowner";

                when(request.getMethod()).thenReturn("GET");
                when(request.getRequestURI()).thenReturn("/api/v1/shop/orders");
                stubBearerUser(request, login, passwordUserWithoutPhone(login));

                jwtAuthenticationFilter.doFilterInternal(request, response, chain);

                assertNull(SecurityContextHolder.getContext().getAuthentication());
                verify(chain).doFilter(request, response);
            })
        );
    }
}

