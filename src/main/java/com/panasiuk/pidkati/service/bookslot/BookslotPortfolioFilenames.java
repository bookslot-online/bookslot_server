package com.panasiuk.pidkati.service.bookslot;

import java.util.regex.Pattern;

/** Public portfolio object keys served by `/portfolio-files/{workspaceId}/{filename}`. */
public final class BookslotPortfolioFilenames {

    private static final Pattern PUBLIC = Pattern.compile(
            "pf_[a-zA-Z0-9]{6,16}\\.(jpg|jpeg|png|webp|gif|svg|mp4|webm|mov)");

    private BookslotPortfolioFilenames() {}

    public static boolean isPublicFilename(String filename) {
        return filename != null && PUBLIC.matcher(filename).matches();
    }
}
