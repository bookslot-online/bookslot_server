package com.panasiuk.pidkati.service.email.resend;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.panasiuk.pidkati.common.utils.ExceptionDiagnostics;
import com.panasiuk.pidkati.config.email.AppEmailProperties;
import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Sends mail via Resend HTTPS API (works on Railway Hobby where SMTP is blocked).
 */
@Slf4j
@Component
public class ResendEmailClient {

  private static final String API_BASE = "https://api.resend.com";

  private final AppEmailProperties emailProperties;
  private final RestClient restClient;

  public ResendEmailClient(AppEmailProperties emailProperties) {
    this.emailProperties = emailProperties;
    this.restClient = RestClient.builder().baseUrl(API_BASE).build();
  }

  public void send(EmailRequest request) throws IOException {
    String apiKey = emailProperties.getResendApiKey();
    if (StringUtils.isBlank(apiKey)) {
      throw new IllegalStateException("Resend API key is not configured (RESEND_API_KEY)");
    }
    if (StringUtils.isBlank(emailProperties.getFrom())) {
      throw new IllegalStateException("Sender address is not configured (EMAIL_FROM)");
    }

    String text =
        request.textContent() != null
            ? request.textContent()
            : extractTextFromHtml(request.htmlContent());

    SendEmailBody body =
        new SendEmailBody(
            formatFrom(),
            List.of(request.to()),
            request.subject(),
            request.htmlContent(),
            text,
            buildInlineLogoAttachments());

    try {
      Map<?, ?> response =
          restClient
              .post()
              .uri("/emails")
              .header("Authorization", "Bearer " + apiKey.trim())
              .contentType(MediaType.APPLICATION_JSON)
              .accept(MediaType.APPLICATION_JSON)
              .body(body)
              .retrieve()
              .body(Map.class);
      log.info(
          "Email sent via Resend to {} from {} subject \"{}\" id={}",
          ExceptionDiagnostics.maskEmailForLog(request.to()),
          emailProperties.getFrom(),
          request.subject(),
          response != null ? response.get("id") : null);
    } catch (RestClientResponseException e) {
      log.error(
          "Resend send failed to {} from {} subject \"{}\" — HTTP {}: {}",
          ExceptionDiagnostics.maskEmailForLog(request.to()),
          emailProperties.getFrom(),
          request.subject(),
          e.getStatusCode().value(),
          e.getResponseBodyAsString());
      throw new IOException(
          "Resend API error HTTP " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString(),
          e);
    }
  }

  private String formatFrom() {
    String address = emailProperties.getFrom().trim();
    String name = emailProperties.getFromName();
    if (StringUtils.isBlank(name)) {
      return address;
    }
    return name.trim() + " <" + address + ">";
  }

  private List<AttachmentBody> buildInlineLogoAttachments() throws IOException {
    ClassPathResource icon = resolveLogoResource();
    if (icon == null || !icon.exists()) {
      return List.of();
    }
    byte[] bytes = icon.getInputStream().readAllBytes();
    String contentType = icon.getFilename() != null && icon.getFilename().endsWith(".svg")
        ? "image/svg+xml"
        : "image/png";
    return List.of(
        new AttachmentBody(icon.getFilename(), Base64.getEncoder().encodeToString(bytes), contentType, "app-icon"));
  }

  private ClassPathResource resolveLogoResource() {
    for (String name : List.of("email-logo.png", "icon.png", "icon.svg")) {
      ClassPathResource resource = new ClassPathResource(name);
      if (resource.exists()) {
        return resource;
      }
    }
    return null;
  }

  private String extractTextFromHtml(String html) {
    if (html == null) {
      return "";
    }
    return html.replaceAll("<[^>]+>", "")
        .replaceAll("&nbsp;", " ")
        .replaceAll("&amp;", "&")
        .replaceAll("&lt;", "<")
        .replaceAll("&gt;", ">")
        .replaceAll("&quot;", "\"")
        .replaceAll("&#39;", "'")
        .trim();
  }

  @JsonInclude(JsonInclude.Include.NON_NULL)
  private record SendEmailBody(
      String from,
      List<String> to,
      String subject,
      String html,
      String text,
      List<AttachmentBody> attachments) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  private record AttachmentBody(
      String filename,
      String content,
      @JsonProperty("content_type") String contentType,
      @JsonProperty("content_id") String contentId) {}

}