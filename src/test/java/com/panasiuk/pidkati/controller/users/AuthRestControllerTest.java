package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.config.WebMvcSliceTestConfig;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.RegisterRequestDTO;
import com.panasiuk.pidkati.dto.users.SessionLimitResponseDTO;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import com.panasiuk.pidkati.service.users.AuthService;
import com.panasiuk.pidkati.service.users.SessionManagementService;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthRestController.class)
@Import({WebMvcSliceTestConfig.class, com.panasiuk.pidkati.security.auth.AuthCookieService.class})
class AuthRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private SessionManagementService sessionManagementService;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @TestFactory
    Stream<DynamicTest> testCheckAvailability() {
        return Stream.of(
            dynamicTest("return availability status for login and email", () -> {
                Map<String, Boolean> availability = Map.of(
                    "loginAvailable", true,
                    "emailAvailable", true
                );
                when(authService.checkAvailability("newuser", "new@example.com", null, null))
                    .thenReturn(availability);
                
                mockMvc.perform(get("/api/auth/check-availability")
                        .param("login", "newuser")
                        .param("email", "new@example.com"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.loginAvailable").value(true))
                    .andExpect(jsonPath("$.emailAvailable").value(true));
            }),
            dynamicTest("return availability status when login is taken", () -> {
                Map<String, Boolean> availability = Map.of(
                    "loginAvailable", true,
                    "emailAvailable", true,
                    "phoneAvailable", true
                );
                when(authService.checkAvailability("existinguser", "new@example.com", null, null))
                    .thenReturn(availability);
                
                mockMvc.perform(get("/api/auth/check-availability")
                        .param("login", "existinguser")
                        .param("email", "new@example.com"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.loginAvailable").value(true))
                    .andExpect(jsonPath("$.emailAvailable").value(true))
                    .andExpect(jsonPath("$.phoneAvailable").value(true));
            }),
            dynamicTest("handle missing login parameter", () -> {
                Map<String, Boolean> availability = Map.of(
                    "loginAvailable", true,
                    "emailAvailable", true
                );
                when(authService.checkAvailability(null, "new@example.com", null, null))
                    .thenReturn(availability);
                
                mockMvc.perform(get("/api/auth/check-availability")
                        .param("email", "new@example.com"))
                    .andExpect(status().isOk());
            }),
            dynamicTest("handle missing email parameter", () -> {
                Map<String, Boolean> availability = Map.of(
                    "loginAvailable", true,
                    "emailAvailable", true
                );
                when(authService.checkAvailability("newuser", null, null, null))
                    .thenReturn(availability);
                
                mockMvc.perform(get("/api/auth/check-availability")
                        .param("login", "newuser"))
                    .andExpect(status().isOk());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testRegister() {
        return Stream.of(
            dynamicTest("register user successfully", () -> {
                RegisterRequestDTO req = new RegisterRequestDTO()
                        .setLogin("newuser")
                        .setEmail("new@example.com")
                        .setPassword("password123")
                        .setFirstName("John")
                        .setLastName("Doe");
                
                AuthResponseDTO response = new AuthResponseDTO()
                        .setAccessToken(null)
                        .setUser(null)
                        .setError(null);
                
                when(authService.register(any(), any())).thenReturn(response);
                
                mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"newuser\",\"email\":\"new@example.com\",\"password\":\"password123\",\"firstName\":\"John\",\"lastName\":\"Doe\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").doesNotExist());
            }),
            dynamicTest("return 409 when login is taken", () -> {
                AuthResponseDTO response = new AuthResponseDTO()
                        .setAccessToken(null)
                        .setUser(null)
                        .setError("LOGIN_TAKEN");
                
                when(authService.register(any(), any())).thenReturn(response);
                
                mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"existinguser\",\"email\":\"new@example.com\",\"password\":\"password123\",\"firstName\":\"John\",\"lastName\":\"Doe\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("LOGIN_TAKEN"));
            }),
            dynamicTest("return 409 when registration is rejected", () -> {
                AuthResponseDTO response = new AuthResponseDTO()
                        .setAccessToken(null)
                        .setUser(null)
                        .setError("REGISTRATION_REJECTED");
                
                when(authService.register(any(), any())).thenReturn(response);
                
                mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"newuser\",\"email\":\"existing@example.com\",\"password\":\"password123\",\"firstName\":\"John\",\"lastName\":\"Doe\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("REGISTRATION_REJECTED"));
            }),
            dynamicTest("return 400 when email is missing", () -> {
                mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"newuser\",\"password\":\"password123\",\"firstName\":\"John\",\"lastName\":\"Doe\"}"))
                    .andExpect(status().isBadRequest());
            }),
            dynamicTest("return 400 when password is missing", () -> {
                mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"newuser\",\"email\":\"new@example.com\",\"firstName\":\"John\",\"lastName\":\"Doe\"}"))
                    .andExpect(status().isBadRequest());
            }),
            dynamicTest("return 400 when firstName is missing", () -> {
                mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"newuser\",\"email\":\"new@example.com\",\"password\":\"password123\",\"lastName\":\"Doe\"}"))
                    .andExpect(status().isBadRequest());
            }),
            dynamicTest("return 400 when lastName is missing", () -> {
                mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"newuser\",\"email\":\"new@example.com\",\"password\":\"password123\",\"firstName\":\"John\"}"))
                    .andExpect(status().isBadRequest());
            }),
            dynamicTest("return 400 when login is missing", () -> {
                mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@example.com\",\"password\":\"password123\",\"firstName\":\"John\",\"lastName\":\"Doe\"}"))
                    .andExpect(status().isBadRequest());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testLogin() {
        return Stream.of(
            dynamicTest("login successfully with email", () -> {
                AuthResponseDTO response = new AuthResponseDTO()
                        .setAccessToken(null)
                        .setUser(null)
                        .setError(null);
                
                when(authService.login(any(), any())).thenReturn(response);
                
                mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\",\"password\":\"password123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").doesNotExist());
            }),
            dynamicTest("login successfully with login", () -> {
                AuthResponseDTO response = new AuthResponseDTO()
                        .setAccessToken(null)
                        .setUser(null)
                        .setError(null);
                
                when(authService.login(any(), any())).thenReturn(response);
                
                mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"user1\",\"password\":\"password123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").doesNotExist());
            }),
            dynamicTest("login successfully with phone", () -> {
                AuthResponseDTO response = new AuthResponseDTO()
                        .setAccessToken(null)
                        .setUser(null)
                        .setError(null);

                when(authService.login(any(), any())).thenReturn(response);

                mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"+420731484878\",\"password\":\"password123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").doesNotExist());
            }),
            dynamicTest("return 401 for invalid credentials", () -> {
                when(authService.login(any(), any())).thenReturn(null);
                
                mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\",\"password\":\"wrongpassword\"}"))
                    .andExpect(status().isUnauthorized());
            }),
            dynamicTest("return 429 when session limit exceeded", () -> {
                SessionLimitResponseDTO response = new SessionLimitResponseDTO()
                        .setError("SESSION_LIMIT_EXCEEDED")
                        .setMessage("Maximum number of active sessions reached")
                        .setActiveSessions(List.of())
                        .setMaxSessions(1);
                
                when(authService.login(any(), any())).thenReturn(response);
                
                mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\",\"password\":\"password123\"}"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.error").value("SESSION_LIMIT_EXCEEDED"))
                    .andExpect(jsonPath("$.maxSessions").value(1));
            }),
            dynamicTest("return 400 when password is missing", () -> {
                mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\"}"))
                    .andExpect(status().isBadRequest());
            }),
            dynamicTest("return 400 when email, login, and phone are missing", () -> {
                mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"password123\"}"))
                    .andExpect(status().isBadRequest());
            }),
            dynamicTest("logout clears session cookie", () -> {
                reset(sessionManagementService, jwtTokenService);
                mockMvc.perform(post("/api/auth/logout"))
                    .andExpect(status().isNoContent())
                    .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
            }),
            dynamicTest("unauthenticated logout still clears at cookie and is not 401", () -> {
                reset(sessionManagementService, jwtTokenService);
                mockMvc.perform(post("/api/auth/logout")
                        .cookie(new Cookie("at", "stale-jwt")))
                    .andExpect(status().isNoContent())
                    .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(
                            org.hamcrest.Matchers.containsString("at="),
                            org.hamcrest.Matchers.containsString("Max-Age=0"))));
                verify(sessionManagementService, never()).deleteSession(any(), any());
                verify(sessionManagementService, never()).deleteAllSessions(any());
            }),
            dynamicTest("authenticated logout clears cookie and deletes mongo session", () -> {
                reset(sessionManagementService, jwtTokenService);
                org.springframework.security.core.Authentication auth =
                        org.springframework.security.authentication.UsernamePasswordAuthenticationToken
                                .authenticated("user1", null, List.of());
                when(jwtTokenService.getDeviceId("live-jwt")).thenReturn("device-9");

                mockMvc.perform(post("/api/auth/logout")
                        .cookie(new Cookie("at", "live-jwt"))
                        .with(authentication(auth)))
                    .andExpect(status().isNoContent())
                    .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
                verify(sessionManagementService).deleteSession("user1", "device-9");
            })
        );
    }
}

