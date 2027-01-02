package com.panasiuk.pidkati.service.bookslot.calendar;

import java.util.Map;

public record CaldavResponse(int status, Map<String, String> headers, String body) {

    public CaldavResponse {
        headers = headers == null ? Map.of() : Map.copyOf(headers);
        body = body == null ? "" : body;
    }
}
