package com.panasiuk.pidkati.service.bookslot.calendar;

import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

@Component
public class RestTemplateGoogleCalendarHttp implements GoogleCalendarHttp {

    static final int FAILURE_BODY_LIMIT = 240;

    private final RestTemplate restTemplate;

    public RestTemplateGoogleCalendarHttp(RestTemplateBuilder restTemplateBuilder) {
        this.restTemplate = restTemplateBuilder.build();
    }

    @Override
    public String postForm(String url, MultiValueMap<String, String> form) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                    url, new HttpEntity<>(form, headers), String.class);
            return emptyIfNull(response.getBody());
        } catch (RestClientResponseException e) {
            throw toHttpException(e);
        }
    }

    @Override
    public String json(String method, String url, String bearer, String jsonBody) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(bearer);
        if (jsonBody != null) {
            headers.setContentType(MediaType.APPLICATION_JSON);
        }
        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    url,
                    HttpMethod.valueOf(method),
                    new HttpEntity<>(jsonBody, headers),
                    String.class);
            return emptyIfNull(response.getBody());
        } catch (RestClientResponseException e) {
            throw toHttpException(e);
        }
    }

    static String failureMessage(int status, String body) {
        String snippet = StringUtils.normalizeSpace(StringUtils.defaultString(body));
        if (StringUtils.isBlank(snippet)) {
            return "google_http:" + status;
        }
        if (snippet.length() > FAILURE_BODY_LIMIT) {
            snippet = snippet.substring(0, FAILURE_BODY_LIMIT);
        }
        return "google_http:" + status + ":" + snippet;
    }

    private static GoogleCalendarHttpException toHttpException(RestClientResponseException e) {
        return new GoogleCalendarHttpException(e.getStatusCode().value(), failureMessage(e.getStatusCode().value(), e.getResponseBodyAsString()));
    }

    private static String emptyIfNull(String body) {
        return body == null ? "" : body;
    }
}
