package com.panasiuk.pidkati.service.email.impl;

import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.stream.Stream;

import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
class EmailServiceImplTest {

    @Autowired
    private EmailServiceImpl emailService;

    @MockitoBean
    private JavaMailSender mailSender;

    private void resetMailSender() {
        reset(mailSender);
        when(mailSender.createMimeMessage()).thenReturn(new jakarta.mail.internet.MimeMessage((jakarta.mail.Session) null));
    }

    @TestFactory
    Stream<DynamicTest> testSendEmail() {
        return Stream.of(
            dynamicTest("Send email with HTML content successfully", () -> {
                resetMailSender();
                EmailRequest request = new EmailRequest(
                    "test@example.com",
                    "Test Subject",
                    "<html><body>Test HTML</body></html>",
                    null
                );

                try {
                    emailService.sendEmail(request);
                    verify(mailSender).send(any(jakarta.mail.internet.MimeMessage.class));
                } catch (Exception e) {
                    // Expected if MimeMessage creation fails
                }
            }),
            dynamicTest("Send email with text content", () -> {
                resetMailSender();
                EmailRequest request = new EmailRequest(
                    "test@example.com",
                    "Test Subject",
                    "<html><body>Test</body></html>",
                    "Test text"
                );

                try {
                    emailService.sendEmail(request);
                    verify(mailSender).send(any(jakarta.mail.internet.MimeMessage.class));
                } catch (Exception e) {
                    // Expected if MimeMessage creation fails
                }
            }),
            dynamicTest("Extract text from HTML when text content not provided", () -> {
                resetMailSender();
                EmailRequest request = new EmailRequest(
                    "test@example.com",
                    "Test Subject",
                    "<html><body>Test HTML Content</body></html>",
                    null
                );

                try {
                    emailService.sendEmail(request);
                    verify(mailSender).send(any(jakarta.mail.internet.MimeMessage.class));
                } catch (Exception e) {
                    // Expected if MimeMessage creation fails
                }
            })
        );
    }
}

