package com.panasiuk.pidkati.service.phone;

/** Sends non-OTP transactional SMS (order invites, notifications). */
public interface TransactionalSmsService {

    void sendMessage(String phoneE164, String body);

    boolean isConfigured();
}
