package com.panasiuk.pidkati.controller.bookslot.calendar;

import com.panasiuk.pidkati.service.bookslot.calendar.CaldavResponse;
import com.panasiuk.pidkati.service.bookslot.calendar.CaldavService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.nio.charset.StandardCharsets;

@Controller
public class CaldavController {

    private final CaldavService caldavService;

    public CaldavController(CaldavService caldavService) {
        this.caldavService = caldavService;
    }

    @RequestMapping(value = "/.well-known/caldav")
    public ResponseEntity<byte[]> wellKnown() {
        return toEntity(caldavService.wellKnown());
    }

    @RequestMapping(
            value = "/caldav/{workspaceId}/**",
            method = {RequestMethod.OPTIONS, RequestMethod.GET, RequestMethod.HEAD})
    public ResponseEntity<byte[]> caldavGet(
            @PathVariable String workspaceId,
            HttpServletRequest request) {
        return toEntity(caldavService.handle(
                request.getMethod(),
                request.getRequestURI(),
                request.getHeader(HttpHeaders.AUTHORIZATION),
                request.getHeader("Depth"),
                ""));
    }

    static ResponseEntity<byte[]> toEntity(CaldavResponse result) {
        HttpHeaders headers = new HttpHeaders();
        result.headers().forEach(headers::add);
        byte[] body = result.body().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.status(result.status()).headers(headers).body(body);
    }
}
