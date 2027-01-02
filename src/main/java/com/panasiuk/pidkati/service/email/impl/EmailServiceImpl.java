package com.panasiuk.pidkati.service.email.impl;

import com.panasiuk.pidkati.common.utils.ExceptionDiagnostics;
import com.panasiuk.pidkati.config.email.AppEmailProperties;
import com.panasiuk.pidkati.service.email.EmailService;
import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import com.panasiuk.pidkati.service.email.resend.ResendEmailClient;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Implementation of email service
 * @author Denys Panasiuk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;
    private final AppEmailProperties appEmailProperties;
    private final ResendEmailClient resendEmailClient;

    @Value("${spring.mail.host:}")
    private String smtpHost;

    @Value("${spring.mail.port:0}")
    private int smtpPort;

    @Value("${spring.mail.username:}")
    private String smtpUsername;

    @Override
    public void sendEmail(EmailRequest request) throws Exception {
        if (appEmailProperties.useResend()) {
            resendEmailClient.send(request);
            return;
        }
        sendViaSmtp(request);
    }

    private void sendViaSmtp(EmailRequest request) throws Exception {
        MimeMessage mimeMessage = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

        helper.setFrom(new InternetAddress(appEmailProperties.getFrom(), appEmailProperties.getFromName(), "UTF-8"));
        helper.setTo(request.to());
        mimeMessage.setSubject(request.subject(), "UTF-8");

        String textContent = request.textContent() != null
            ? request.textContent()
            : extractTextFromHtml(request.htmlContent());
        helper.setText(textContent, request.htmlContent());

        addInlineIcon(helper);

        try {
            mailSender.send(mimeMessage);
            log.info(
                "Email sent to {} from {} via {}:{} subject \"{}\"",
                ExceptionDiagnostics.maskEmailForLog(request.to()),
                appEmailProperties.getFrom(),
                smtpHost,
                smtpPort,
                request.subject()
            );
        } catch (Exception e) {
            logEmailSendFailure(request, e);
            throw e;
        }
    }

    private void logEmailSendFailure(EmailRequest request, Exception e) {
        if (StringUtils.isBlank(smtpUsername)) {
            log.error("SMTP is not configured: spring.mail.username / SMTP_USERNAME is empty");
        }
        if (StringUtils.isBlank(appEmailProperties.getFrom())) {
            log.error("Sender address is not configured: app.email.from / EMAIL_FROM is empty");
        }
        log.error(
            "SMTP send failed to {} from {} via {}:{} subject \"{}\" — {}",
            ExceptionDiagnostics.maskEmailForLog(request.to()),
            appEmailProperties.getFrom(),
            smtpHost,
            smtpPort,
            request.subject(),
            ExceptionDiagnostics.rootCauseSummary(e),
            e
        );
    }

    private void addInlineIcon(MimeMessageHelper helper) {
        try {
            ClassPathResource iconResource = new ClassPathResource("email-logo.png");
            if (iconResource.exists()) {
                helper.addInline("app-icon", iconResource, "image/png");
                return;
            }
            iconResource = new ClassPathResource("icon.png");
            if (iconResource.exists()) {
                helper.addInline("app-icon", iconResource, "image/png");
                return;
            }
            iconResource = new ClassPathResource("icon.svg");
            if (iconResource.exists()) {
                helper.addInline("app-icon", iconResource, "image/svg+xml");
            }
        } catch (Exception e) {
            log.warn("Failed to add inline icon to email", e);
        }
    }

    private String extractTextFromHtml(String html) {
        return html.replaceAll("<[^>]+>", "")
            .replaceAll("&nbsp;", " ")
            .replaceAll("&amp;", "&")
            .replaceAll("&lt;", "<")
            .replaceAll("&gt;", ">")
            .replaceAll("&quot;", "\"")
            .replaceAll("&#39;", "'")
            .trim();
    }
}