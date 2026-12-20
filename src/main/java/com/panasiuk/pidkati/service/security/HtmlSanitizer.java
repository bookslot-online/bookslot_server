package com.panasiuk.pidkati.service.security;

import java.util.Map;

public interface HtmlSanitizer {

    String sanitizeOwnerHtml(String html);

    Map<String, String> sanitizeOwnerHtmlMap(Map<String, String> byLocale);
}
