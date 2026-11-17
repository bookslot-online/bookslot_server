package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.dto.users.ActiveSessionDTO;
import com.panasiuk.pidkati.model.users.ActiveSession;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.Mockito.*;

@SpringBootTest
class SessionManagementServiceImplTest {

    @Autowired
    private SessionManagementServiceImpl sessionManagementService;

    @MockitoBean
    private ActiveSessionService activeSessionService;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private DeviceUtils deviceUtils;

    @TestFactory
    Stream<DynamicTest> testGetActiveSessions() {
        return Stream.of(
            dynamicTest("Return active sessions with current device marked", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("Authorization")).thenReturn("Bearer token123");
                
                ActiveSession session1 = new ActiveSession();
                session1.setDeviceId("device1");
                ActiveSession session2 = new ActiveSession();
                session2.setDeviceId("device2");
                
                when(jwtTokenService.getDeviceId("token123")).thenReturn("device1");
                when(activeSessionService.getActiveSessions("user1")).thenReturn(List.of(session1, session2));
                
                List<ActiveSessionDTO> result = sessionManagementService.getActiveSessions("user1", request);
                
                assertEquals(2, result.size());
                verify(activeSessionService).getActiveSessions("user1");
            }),
            dynamicTest("Use generated device ID when token has no device ID", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("Authorization")).thenReturn("Bearer token123");
                
                ActiveSession session = new ActiveSession();
                session.setDeviceId("device1");
                
                when(jwtTokenService.getDeviceId("token123")).thenReturn(null);
                when(deviceUtils.generateDeviceId(request)).thenReturn("generated_device");
                when(activeSessionService.getActiveSessions("user1")).thenReturn(List.of(session));
                
                List<ActiveSessionDTO> result = sessionManagementService.getActiveSessions("user1", request);
                
                assertEquals(1, result.size());
                verify(deviceUtils).generateDeviceId(request);
            }),
            dynamicTest("Return empty list when no sessions", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("Authorization")).thenReturn("Bearer token123");
                
                when(jwtTokenService.getDeviceId("token123")).thenReturn("device1");
                when(activeSessionService.getActiveSessions("user1")).thenReturn(List.of());
                
                List<ActiveSessionDTO> result = sessionManagementService.getActiveSessions("user1", request);
                
                assertTrue(result.isEmpty());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testDeleteSession() {
        return Stream.of(
            dynamicTest("Delete specific session", () -> {
                sessionManagementService.deleteSession("user1", "device123");
                
                verify(activeSessionService).deleteSession("user1", "device123");
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testDeleteAllSessions() {
        return Stream.of(
            dynamicTest("Delete all sessions for user", () -> {
                sessionManagementService.deleteAllSessions("user1");
                
                verify(activeSessionService).deleteAllSessions("user1");
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testUpdateActivity() {
        return Stream.of(
            dynamicTest("Update activity with device ID from token", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("Authorization")).thenReturn("Bearer token123");
                when(jwtTokenService.getDeviceId("token123")).thenReturn("device123");
                
                sessionManagementService.updateActivity("user1", request);
                
                verify(activeSessionService).updateLastActivity("user1", "device123");
            }),
            dynamicTest("Throw exception when device ID cannot be extracted", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("Authorization")).thenReturn(null);
                
                assertThrows(IllegalArgumentException.class, () -> {
                    sessionManagementService.updateActivity("user1", request);
                });
            }),
            dynamicTest("Throw exception when device ID is blank", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("Authorization")).thenReturn("Bearer token123");
                when(jwtTokenService.getDeviceId("token123")).thenReturn("   ");
                
                assertThrows(IllegalArgumentException.class, () -> {
                    sessionManagementService.updateActivity("user1", request);
                });
            }),
            dynamicTest("Handle token without Bearer prefix", () -> {
                HttpServletRequest request = mock(HttpServletRequest.class);
                when(request.getHeader("Authorization")).thenReturn("token123");
                
                assertThrows(IllegalArgumentException.class, () -> {
                    sessionManagementService.updateActivity("user1", request);
                });
            })
        );
    }
}

