package com.panasiuk.pidkati.config.email;

import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Email sender settings. When {@code delivery} is {@code auto}, Resend is used if {@code resendApiKey} is set.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.email")
public class AppEmailProperties {

  private String from = "noreply@bookslot.online";

  private String fromName = "Bookslot";

  /**
   * {@code smtp}, {@code resend}, or {@code auto} (default: Resend when API key is present, else SMTP).
   */
  private String delivery = "auto";

  private String resendApiKey = "";

  public boolean useResend() {
    return switch (delivery == null ? "auto" : delivery.trim().toLowerCase()) {
      case "resend" -> true;
      case "smtp" -> false;
      default -> StringUtils.isNotBlank(resendApiKey);
    };
  }
}