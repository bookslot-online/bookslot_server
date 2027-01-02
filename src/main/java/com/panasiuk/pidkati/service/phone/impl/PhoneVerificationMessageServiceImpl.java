package com.panasiuk.pidkati.service.phone.impl;

import com.panasiuk.pidkati.service.i18n.I18nService;
import com.panasiuk.pidkati.service.phone.PhoneVerificationMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PhoneVerificationMessageServiceImpl implements PhoneVerificationMessageService {

    static final String MESSAGE_KEY = "phone.verification";

    private final I18nService i18nService;

    @Override
    public String buildMessage(String code, String locale) {
        String template = i18nService.translateWithFallback(MESSAGE_KEY, locale);
        return template.replace("{code}", code);
    }
}
