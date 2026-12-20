package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import jakarta.servlet.http.HttpServletRequest;

public interface UserPasswordSetupService {

    AuthResponseDTO setupInitialPassword(
            String login,
            String password,
            String currentPassword,
            String mfaCode,
            HttpServletRequest request);
}
