package com.panasiuk.pidkati.service.phone.impl;

import com.panasiuk.pidkati.service.i18n.I18nService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PhoneVerificationMessageServiceImplTest {

    @Mock
    private I18nService i18nService;

    @InjectMocks
    private PhoneVerificationMessageServiceImpl messageService;

    @Test
    void buildMessageUsesLocalizedTemplate() {
        when(i18nService.translateWithFallback(
            PhoneVerificationMessageServiceImpl.MESSAGE_KEY,
            "uk"
        )).thenReturn("Ваш SushiBoss код підтвердження: {code}");

        String message = messageService.buildMessage("123456", "uk");

        assertEquals("Ваш SushiBoss код підтвердження: 123456", message);
    }
}
