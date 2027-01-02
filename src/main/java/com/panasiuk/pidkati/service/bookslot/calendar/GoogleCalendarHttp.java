package com.panasiuk.pidkati.service.bookslot.calendar;

import org.springframework.util.MultiValueMap;

public interface GoogleCalendarHttp {

    String postForm(String url, MultiValueMap<String, String> form);

    String json(String method, String url, String bearer, String jsonBody);
}
