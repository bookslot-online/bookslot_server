package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.security.auth.AuthCookieService;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthSessionServiceImplTest {

    @Mock
    private ActiveSessionService sessionService;

    @Mock
    private DeviceUtils deviceUtils;

    @Mock
    private JwtTokenService jwtTokenService;

    private final AuthCookieService authCookieService = new AuthCookieService();

    @Test
    void createSessionSetsHttpOnlyCookieAndOmitsJwtFromBody() {
        AuthSessionServiceImpl service = new AuthSessionServiceImpl(
                sessionService, deviceUtils, jwtTokenService, authCookieService);
        User user = new User();
        user.setLogin("user1");
        AuthSessionContext context = new AuthSessionContext()
                .setDeviceId("device1")
                .setDeviceInfo("Chrome")
                .setUserAgent("Mozilla")
                .setIpAddress("127.0.0.1");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtTokenService.generateAccessToken(user, "device1")).thenReturn("jwt-value");

        AuthResponseDTO dto = service.createSession(user, context, request, response);

        assertNull(dto.getAccessToken());
        String header = response.getHeader(HttpHeaders.SET_COOKIE);
        assertTrue(header != null && header.contains("at=jwt-value"));
        assertTrue(header.contains("Max-Age=36000"));
        verify(sessionService).createOrUpdateSession("user1", "device1", "Chrome", "Mozilla", "127.0.0.1");
    }
}
