package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.service.users.oauth.OAuthUserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

@Validated
public interface OAuthLoginService {

    @NotNull
    Object login(@NotNull OAuthUserInfo userInfo, @NotNull HttpServletRequest request);
}
