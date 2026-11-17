package com.panasiuk.pidkati.service.phone;

/**
 * Builds localized SMS bodies for phone verification codes.
 */
public interface PhoneVerificationMessageService {

    String buildMessage(String code, String locale);
}
