package com.panasiuk.pidkati.service.users;

import org.apache.commons.lang3.StringUtils;

/**
 * Password rules aligned with the registration form on the UI.
 */
public final class PasswordPolicyValidator {

    private PasswordPolicyValidator() {
    }

    public static void validateNewPassword(String password) {
        if (StringUtils.isBlank(password)) {
            throw new IllegalArgumentException("Password is required");
        }
        if (password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters");
        }
        if (!password.chars().anyMatch(Character::isUpperCase)) {
            throw new IllegalArgumentException("Password must contain an uppercase letter");
        }
        if (!password.chars().anyMatch(Character::isDigit)) {
            throw new IllegalArgumentException("Password must contain a digit");
        }
        if (password.chars().noneMatch(ch -> !Character.isLetterOrDigit(ch))) {
            throw new IllegalArgumentException("Password must contain a special character");
        }
    }
}
