package com.panasiuk.pidkati.controller.bookslot.calendar;

import com.panasiuk.pidkati.service.bookslot.calendar.CaldavResponse;
import com.panasiuk.pidkati.service.bookslot.calendar.CaldavService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
public class CaldavFilter extends OncePerRequestFilter {

    static final String METHOD_OVERRIDE = "X-HTTP-Method-Override";
    static final int MAX_BODY_BYTES = 262144;
    private static final String CALDAV_PREFIX = "/caldav/";
    private static final String WELL_KNOWN = "/.well-known/caldav";

    private final CaldavService caldavService;

    public CaldavFilter(CaldavService caldavService) {
        this.caldavService = caldavService;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = requestPath(request);
        return !path.startsWith(CALDAV_PREFIX) && !WELL_KNOWN.equals(path);
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        if (declaredContentLengthExceedsCap(request)) {
            write(response, payloadTooLarge());
            return;
        }
        byte[] bodyBytes = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
        if (bodyBytes.length > MAX_BODY_BYTES) {
            write(response, payloadTooLarge());
            return;
        }
        String body = new String(bodyBytes, StandardCharsets.UTF_8);
        CaldavResponse result = caldavService.handle(
                davMethod(request),
                requestPath(request),
                request.getHeader("Authorization"),
                request.getHeader("Depth"),
                body);
        write(response, result);
    }

    private static boolean declaredContentLengthExceedsCap(HttpServletRequest request) {
        String header = request.getHeader("Content-Length");
        if (StringUtils.isBlank(header)) {
            return false;
        }
        try {
            return Long.parseLong(header.trim()) > MAX_BODY_BYTES;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private static CaldavResponse payloadTooLarge() {
        return new CaldavResponse(413, Map.of(), "");
    }

    static void write(HttpServletResponse response, CaldavResponse result) throws IOException {
        response.setStatus(result.status());
        result.headers().forEach(response::setHeader);
        byte[] bytes = result.body().getBytes(StandardCharsets.UTF_8);
        response.setContentLength(bytes.length);
        if (!result.body().isEmpty()) {
            response.getOutputStream().write(bytes);
        }
    }

    static String davMethod(HttpServletRequest request) {
        String method = request.getMethod();
        if (!"POST".equalsIgnoreCase(method)) {
            return method;
        }
        String override = request.getHeader(METHOD_OVERRIDE);
        if (StringUtils.isBlank(override)) {
            return method;
        }
        if (isDavOverride(override)) {
            return override.toUpperCase();
        }
        return method;
    }

    private static boolean isDavOverride(String override) {
        return "PROPFIND".equalsIgnoreCase(override)
                || "REPORT".equalsIgnoreCase(override)
                || "MKCALENDAR".equalsIgnoreCase(override)
                || "PROPPATCH".equalsIgnoreCase(override)
                || "PUT".equalsIgnoreCase(override)
                || "DELETE".equalsIgnoreCase(override)
                || "MKCOL".equalsIgnoreCase(override);
    }

    private static String requestPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri == null ? "" : uri;
    }
}
