package com.panasiuk.pidkati.service.phone.impl;

import com.panasiuk.pidkati.service.phone.TransactionalSmsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Service
@Primary
@ConditionalOnProperty(name = "app.phone-verification.sms-provider", havingValue = "logging", matchIfMissing = true)
@Slf4j
public class LoggingTransactionalSmsService implements TransactionalSmsService {

    @Override
    public void sendMessage(String phoneE164, String body) {
        log.info("Transactional SMS to {}: {}", phoneE164, body);
    }

    @Override
    public boolean isConfigured() {
        return true;
    }
}
