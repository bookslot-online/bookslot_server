package com.panasiuk.pidkati.service.phone.impl;

import com.panasiuk.pidkati.config.phone.PhoneVerificationProperties;
import com.panasiuk.pidkati.service.phone.PhoneVerificationMessageService;
import com.panasiuk.pidkati.service.phone.SmsSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Free SMS provider for development: logs the verification code instead of sending a real SMS.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LoggingSmsSender implements SmsSender {

    private final PhoneVerificationProperties properties;
    private final PhoneVerificationMessageService messageService;

    @Override
    public void sendVerificationCode(String phoneE164, String code, String locale) {
        String message = messageService.buildMessage(code, locale);
        String sender = properties.getSmsSenderId();
        log.info("SMS verification from {} to {} [{}]: {}", sender, phoneE164, locale, message);
    }

    @Override
    public boolean isConfigured() {
        return true;
    }
}
