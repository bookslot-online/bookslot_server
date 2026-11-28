package com.panasiuk.pidkati.service.users;

import org.apache.commons.lang3.StringUtils;

/**
 * Password rules aligned with the registration form on the UI.
 */
public final class PasswordPolicyValidator {

    public static final String PASSWORD_REQUIRED = "PASSWORD_REQUIRED";
    public static final String PASSWORD_TOO_SHORT = "PASSWORD_TOO_SHORT";
    public static final String PASSWORD_MISSING_UPPERCASE = "PASSWORD_MISSING_UPPERCASE";
    public static final String PASSWORD_MISSING_DIGIT = "PASSWORD_MISSING_DIGIT";
    public static final String PASSWORD_MISSING_SPECIAL = "PASSWORD_MISSING_SPECIAL";

    private PasswordPolicyValidator() {
    }

  /**
   * Returns a machine-readable error code when the password does not meet policy, otherwise {@code null}.
   */
    public static String policyErrorCode(String password) {
        if (StringUtils.isBlank(password)) {
            return PASSWORD_REQUIRED;
        }
        if (password.length() < 8) {
            return PASSWORD_TOO_SHORT;
        }
        if (!password.chars().anyMatch(Character::isUpperCase)) {
            return PASSWORD_MISSING_UPPERCASE;
        }
        if (!password.chars().anyMatch(Character::isDigit)) {
            return PASSWORD_MISSING_DIGIT;
        }
        if (password.chars().noneMatch(ch -> !Character.isLetterOrDigit(ch))) {
            return PASSWORD_MISSING_SPECIAL;
        }
        return null;
    }

    public static void validateNewPassword(String password) {
        String code = policyErrorCode(password);
        if (code != null) {
            throw new IllegalArgumentException(messageForCode(code));
        }
    }

    private static String messageForCode(String code) {
        return switch (code) {
            case PASSWORD_REQUIRED -> "Password is required";
            case PASSWORD_TOO_SHORT -> "Password must be at least 8 characters";
            case PASSWORD_MISSING_UPPERCASE -> "Password must contain an uppercase letter";
            case PASSWORD_MISSING_DIGIT -> "Password must contain a digit";
            case PASSWORD_MISSING_SPECIAL -> "Password must contain a special character";
            default -> "Password does not meet requirements";
        };
    }
}
