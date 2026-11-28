package com.panasiuk.pidkati.config.email;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppEmailPropertiesTest {

  @Test
  void autoUsesResendWhenApiKeyPresent() {
    AppEmailProperties props = new AppEmailProperties();
    props.setDelivery("auto");
    props.setResendApiKey("re_test");
    assertTrue(props.useResend());
  }

  @Test
  void autoUsesSmtpWhenApiKeyMissing() {
    AppEmailProperties props = new AppEmailProperties();
    props.setDelivery("auto");
    assertFalse(props.useResend());
  }

  @Test
  void deliverySmtpIgnoresApiKey() {
    AppEmailProperties props = new AppEmailProperties();
    props.setDelivery("smtp");
    props.setResendApiKey("re_test");
    assertFalse(props.useResend());
  }
}