package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.SanitizedUserDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.security.auth.AuthCookieService;
import com.panasiuk.pidkati.security.auth.ServletResponses;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
@RequiredArgsConstructor
public class AuthSessionServiceImpl implements AuthSessionService {

    private final ActiveSessionService sessionService;
    private final DeviceUtils deviceUtils;
    private final JwtTokenService jwtTokenService;
    private final AuthCookieService authCookieService;

    @Override
    public AuthSessionContext resolveContext(HttpServletRequest request) {
        String deviceId = deviceUtils.generateDeviceId(request);
        String deviceInfo = deviceUtils.parseDeviceInfo(request);
        String userAgent = request.getHeader("User-Agent");
        String ipAddress = deviceUtils.getClientIpAddress(request);

        return new AuthSessionContext()
            .setDeviceId(deviceId)
            .setDeviceInfo(deviceInfo)
            .setUserAgent(userAgent)
            .setIpAddress(ipAddress);
    }

    @Override
    public AuthResponseDTO createSession(User user, AuthSessionContext context, HttpServletRequest request, HttpServletResponse response) {
        sessionService.createOrUpdateSession(
            user.getLogin(),
            context.getDeviceId(),
            context.getDeviceInfo(),
            context.getUserAgent(),
            context.getIpAddress()
        );

        String accessToken = jwtTokenService.generateAccessToken(user, context.getDeviceId());
        HttpServletRequest cookieRequest = request != null ? request : currentRequest();
        HttpServletResponse cookieResponse = response != null ? response : ServletResponses.current();
        authCookieService.setAccessToken(cookieRequest, cookieResponse, accessToken);
        return new AuthResponseDTO()
            .setAccessToken(null)
            .setUser(SanitizedUserDTO.from(user))
            .setError(null)
            .setNewUser(false);
    }

    private HttpServletRequest currentRequest() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servletAttrs) {
            return servletAttrs.getRequest();
        }
        return null;
    }
}
