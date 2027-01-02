package com.panasiuk.pidkati.service.bookslot;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Set;

/** Maps browser Content-Type / filename to a stored portfolio media type. */
public final class BookslotPortfolioMediaTypes {

    static final Set<String> ALLOWED = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif",
            "video/mp4", "video/webm", "video/quicktime");

    private BookslotPortfolioMediaTypes() {}

    public static String resolve(String contentType, String filename) {
        String type = aliases(stripParameters(contentType));
        if (ALLOWED.contains(type)) {
            return type;
        }
        String fromName = fromFilename(filename);
        if (fromName != null) {
            return fromName;
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unsupported_media");
    }

    static String stripParameters(String contentType) {
        if (contentType == null) {
            return "";
        }
        String raw = contentType.trim().toLowerCase(Locale.ROOT);
        int semi = raw.indexOf(';');
        return semi >= 0 ? raw.substring(0, semi).trim() : raw;
    }

    private static String aliases(String type) {
        return switch (type) {
            case "video/x-m4v", "video/x-mp4", "application/mp4" -> "video/mp4";
            case "video/x-quicktime" -> "video/quicktime";
            default -> type;
        };
    }

    private static String fromFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return null;
        }
        String name = filename.trim().toLowerCase(Locale.ROOT);
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        if (name.endsWith(".mp4") || name.endsWith(".m4v")) {
            return "video/mp4";
        }
        if (name.endsWith(".webm")) {
            return "video/webm";
        }
        if (name.endsWith(".mov")) {
            return "video/quicktime";
        }
        if (name.endsWith(".png")) {
            return "image/png";
        }
        if (name.endsWith(".webp")) {
            return "image/webp";
        }
        if (name.endsWith(".gif")) {
            return "image/gif";
        }
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        return null;
    }
}
