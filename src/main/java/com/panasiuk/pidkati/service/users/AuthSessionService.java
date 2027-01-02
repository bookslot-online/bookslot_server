package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.users.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

@Validated
public interface AuthSessionService {

    @NotNull
    AuthSessionContext resolveContext(@NotNull HttpServletRequest request);

    @NotNull
    AuthResponseDTO createSession(
            @NotNull User user,
            @NotNull AuthSessionContext context,
            HttpServletRequest request,
            HttpServletResponse response);
}
