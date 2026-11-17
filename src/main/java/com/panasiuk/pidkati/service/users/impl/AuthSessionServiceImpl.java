package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.SanitizedUserDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthSessionServiceImpl implements AuthSessionService {

    private final ActiveSessionService sessionService;
    private final DeviceUtils deviceUtils;
    private final JwtTokenService jwtTokenService;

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
    public AuthResponseDTO createSession(User user, AuthSessionContext context) {
        sessionService.createOrUpdateSession(
            user.getLogin(),
            context.getDeviceId(),
            context.getDeviceInfo(),
            context.getUserAgent(),
            context.getIpAddress()
        );

        String accessToken = jwtTokenService.generateAccessToken(user, context.getDeviceId());
        return new AuthResponseDTO()
            .setAccessToken(accessToken)
            .setUser(SanitizedUserDTO.from(user))
            .setError(null)
            .setNewUser(false);
    }
}
