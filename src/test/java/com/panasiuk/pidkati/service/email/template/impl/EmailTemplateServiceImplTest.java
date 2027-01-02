package com.panasiuk.pidkati.service.email.template.impl;

import com.panasiuk.pidkati.common.velocity.TemplatingService;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService;
import com.panasiuk.pidkati.service.i18n.I18nService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@SpringBootTest
class EmailTemplateServiceImplTest {

    @Autowired
    private EmailTemplateServiceImpl emailTemplateService;

    @MockitoBean
    private I18nService i18nService;

    @MockitoBean
    private TemplatingService templatingService;

    @Test
    void generateMfaCode_buildsSubjectAndBody() {
        when(i18nService.translateWithFallback(anyString(), eq("en"))).thenReturn("translated");
        when(templatingService.merge(anyString(), any(), anyString())).thenReturn("<html><body>123456</body></html>");

        EmailTemplateService.EmailContent content = emailTemplateService.generateMfaCode("en", "123456");

        assertNotNull(content);
        assertNotNull(content.subject());
        assertNotNull(content.htmlContent());
        assertFalse(content.textContent().contains("<"));
    }

    @Test
    void generateExistingAccount_buildsSubjectAndBody() {
        when(i18nService.translateWithFallback(anyString(), eq("en"))).thenReturn("translated");
        when(templatingService.merge(anyString(), any(), anyString()))
            .thenReturn("<html><body>Sign in</body></html>");

        EmailTemplateService.EmailContent content = emailTemplateService.generateExistingAccount(
            "en",
            "https://bookslot.online/auth/login",
            "https://bookslot.online/auth/forgot"
        );

        assertNotNull(content);
        assertNotNull(content.subject());
        assertNotNull(content.htmlContent());
        assertFalse(content.textContent().contains("<"));
    }
}
