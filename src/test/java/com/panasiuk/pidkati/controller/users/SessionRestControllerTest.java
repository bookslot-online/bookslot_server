package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.config.WebMvcSliceTestConfig;
import com.panasiuk.pidkati.dto.users.ActiveSessionDTO;
import com.panasiuk.pidkati.service.users.SessionManagementService;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SessionRestController.class)
@Import({WebMvcSliceTestConfig.class, com.panasiuk.pidkati.security.auth.AuthCookieService.class})
class SessionRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SessionManagementService sessionManagementService;

    @TestFactory
    Stream<DynamicTest> testGetActiveSessions() {
        return Stream.of(
            dynamicTest("Return active sessions for authenticated user", () -> {
                Authentication auth = org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated("user1", null, List.of());
                
                ActiveSessionDTO session1 = new ActiveSessionDTO();
                ActiveSessionDTO session2 = new ActiveSessionDTO();
                
                when(sessionManagementService.getActiveSessions(eq("user1"), any())).thenReturn(List.of(session1, session2));
                
                mockMvc.perform(get("/api/v1/users/sessions")
                        .with(authentication(auth)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$.length()").value(2));
            }),
            dynamicTest("Return 401 when not authenticated", () -> {
                mockMvc.perform(get("/api/v1/users/sessions"))
                    .andExpect(status().isUnauthorized());
            }),
            dynamicTest("Return empty list when no sessions", () -> {
                Authentication auth = org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated("user1", null, List.of());
                
                when(sessionManagementService.getActiveSessions(eq("user1"), any())).thenReturn(List.of());
                
                mockMvc.perform(get("/api/v1/users/sessions")
                        .with(authentication(auth)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$.length()").value(0));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testDeleteSession() {
        return Stream.of(
            dynamicTest("Delete specific session successfully", () -> {
                Authentication auth = org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated("user1", null, List.of());
                
                mockMvc.perform(delete("/api/v1/users/sessions/device123")
                        .with(authentication(auth)))
                    .andExpect(status().isNoContent())
                    .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
            }),
            dynamicTest("Return 401 when not authenticated", () -> {
                mockMvc.perform(delete("/api/v1/users/sessions/device123"))
                    .andExpect(status().isUnauthorized());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testDeleteAllSessions() {
        return Stream.of(
            dynamicTest("Delete all sessions successfully", () -> {
                Authentication auth = org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated("user1", null, List.of());
                
                mockMvc.perform(delete("/api/v1/users/sessions")
                        .with(authentication(auth)))
                    .andExpect(status().isNoContent())
                    .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
            }),
            dynamicTest("Return 401 when not authenticated", () -> {
                mockMvc.perform(delete("/api/v1/users/sessions"))
                    .andExpect(status().isUnauthorized());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testUpdateActivity() {
        return Stream.of(
            dynamicTest("Update activity successfully", () -> {
                Authentication auth = org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated("user1", null, List.of());
                
                mockMvc.perform(post("/api/v1/users/sessions/activity")
                        .with(authentication(auth)))
                    .andExpect(status().isOk());
            }),
            dynamicTest("Return 401 when not authenticated", () -> {
                mockMvc.perform(post("/api/v1/users/sessions/activity"))
                    .andExpect(status().isUnauthorized());
            }),
            dynamicTest("Return 400 when service throws IllegalArgumentException", () -> {
                Authentication auth = org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated("user1", null, List.of());
                
                org.mockito.Mockito.doThrow(new IllegalArgumentException("Invalid request"))
                    .when(sessionManagementService).updateActivity(eq("user1"), any());
                
                mockMvc.perform(post("/api/v1/users/sessions/activity")
                        .with(authentication(auth)))
                    .andExpect(status().isBadRequest());
            })
        );
    }
}

