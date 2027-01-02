package com.panasiuk.pidkati.service.phone;

/**
 * Sends SMS verification codes. Implementations are swappable (logging, Twilio Messages, Twilio Verify).
 */
public interface SmsSender {

    /** When true, {@link #checkVerificationCode} validates OTP with the provider (e.g. Twilio Verify). */
    default boolean delegatesVerificationToProvider() {
        return false;
    }

    void sendVerificationCode(String phoneE164, String code, String locale);

    /**
     * Checks an OTP with the external provider. Only used when {@link #delegatesVerificationToProvider()} is true.
     */
    default boolean checkVerificationCode(String phoneE164, String code) {
        throw new UnsupportedOperationException("This SMS provider does not verify codes externally");
    }

    boolean isConfigured();
}
