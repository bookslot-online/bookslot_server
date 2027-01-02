package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.model.security.MfaMethod;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class SensitiveChangeStepUpService {

    static final String REQUIRED_MESSAGE = "Current password or MFA code is required";

    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;
    private final TotpSecretCipher totpSecretCipher;
    private final MfaRecoveryCodeService recoveryCodeService;

    public SensitiveChangeStepUpService(
            PasswordEncoder passwordEncoder,
            TotpService totpService,
            TotpSecretCipher totpSecretCipher,
            MfaRecoveryCodeService recoveryCodeService) {
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
        this.totpSecretCipher = totpSecretCipher;
        this.recoveryCodeService = recoveryCodeService;
    }

    public void requireIfSalonAdmin(User user, String currentPassword, String mfaCode) {
        if (!SalonAdminRoles.requiresPrivilegedStepUp(user)) {
            return;
        }
        if (StringUtils.isNotBlank(currentPassword)
                && user.getPassword() != null
                && passwordEncoder.matches(currentPassword, user.getPassword())) {
            return;
        }
        if (StringUtils.isNotBlank(mfaCode) && mfaCodeValid(user, mfaCode)) {
            return;
        }
        throw new IllegalArgumentException(REQUIRED_MESSAGE);
    }

    private boolean mfaCodeValid(User user, String mfaCode) {
        UserMfaSettings mfa = user.getMfa();
        if (mfa == null || !mfa.isEnabled() || mfa.getMethod() == null) {
            return false;
        }
        if (mfa.getMethod() == MfaMethod.TOTP) {
            String secret = totpSecretCipher.decrypt(mfa.getTotpSecret());
            String digits = mfaCode.replaceAll("\\D", "");
            if (digits.matches("\\d{6}") && totpService.verifyCode(secret, digits, 0)) {
                return true;
            }
            return recoveryCodeService.tryConsume(mfa, mfaCode, passwordEncoder);
        }
        return false;
    }
}
