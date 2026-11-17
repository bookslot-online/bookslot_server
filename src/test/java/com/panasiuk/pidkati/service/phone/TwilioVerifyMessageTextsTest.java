package com.panasiuk.pidkati.service.phone;

import com.panasiuk.pidkati.service.i18n.I18nService;
import com.panasiuk.pidkati.service.phone.impl.PhoneVerificationMessageServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TwilioVerifyMessageTextsTest {

    @Mock
    private PhoneVerificationMessageService messageService;

    @InjectMocks
    private TwilioVerifyMessageTexts texts;

    @Test
    void expectedTemplateTextMatchesAppCopy() {
        when(messageService.buildMessage("000000", "uk")).thenReturn("Ваш SushiBoss код підтвердження: 000000");

        assertEquals("Ваш SushiBoss код підтвердження: {{code}}", texts.expectedTemplateText("uk-UA"));
    }
}
