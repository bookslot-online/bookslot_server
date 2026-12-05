package com.panasiuk.pidkati.service.bookslot;

import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Portfolio / hero / treatment uploads: 20 MB images, 80 MB video (hero-capable types). */
public final class BookslotPortfolioMediaLimits {

    public static final long IMAGE_MAX_BYTES = 20L * 1024 * 1024;
    public static final long VIDEO_MAX_BYTES = 80L * 1024 * 1024;

    private static final String PHOTO_VIDEO_MESSAGE =
            "File is too large (photos 20 MB, video 80 MB).";
    private static final String IMAGE_MESSAGE = "Image is too large. Maximum size is 20 MB.";

    private BookslotPortfolioMediaLimits() {}

    public static void assertWithinLimit(MultipartFile file, String contentType) {
        if (file == null) {
            return;
        }
        long size = file.getSize();
        if (size <= 0) {
            return;
        }
        boolean video = isVideoContentType(contentType);
        long max = video ? VIDEO_MAX_BYTES : IMAGE_MAX_BYTES;
        if (size > max) {
            String message = video ? PHOTO_VIDEO_MESSAGE : IMAGE_MESSAGE;
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, message);
        }
    }

    static boolean isVideoContentType(String contentType) {
        return contentType != null && contentType.startsWith("video/");
    }
}