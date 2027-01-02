package com.panasiuk.pidkati.service.users;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PasswordPolicyValidatorTest {

    @Test
    void acceptsStrongPassword() {
        assertNull(PasswordPolicyValidator.policyErrorCode("Password1!"));
    }

    @Test
    void rejectsWeakPasswordsWithCodes() {
        assertEquals(PasswordPolicyValidator.PASSWORD_TOO_SHORT, PasswordPolicyValidator.policyErrorCode("Pass1!"));
        assertEquals(
                PasswordPolicyValidator.PASSWORD_MISSING_UPPERCASE,
                PasswordPolicyValidator.policyErrorCode("password1!")
        );
        assertEquals(
                PasswordPolicyValidator.PASSWORD_MISSING_DIGIT,
                PasswordPolicyValidator.policyErrorCode("Password!")
        );
        assertEquals(
                PasswordPolicyValidator.PASSWORD_MISSING_SPECIAL,
                PasswordPolicyValidator.policyErrorCode("Password1")
        );
    }
}