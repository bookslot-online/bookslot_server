package com.panasiuk.pidkati.common.utils;

import org.apache.commons.lang3.StringUtils;

public final class ExceptionDiagnostics {

    private ExceptionDiagnostics() {
    }

    public static String rootCauseSummary(Throwable throwable) {
        if (throwable == null) {
            return "unknown";
        }
        Throwable root = throwable;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = StringUtils.defaultIfBlank(root.getMessage(), "no message");
        return root.getClass().getSimpleName() + ": " + message;
    }

    public static String maskEmailForLog(String email) {
        if (StringUtils.isBlank(email)) {
            return "***";
        }
        String trimmed = email.trim();
        int at = trimmed.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        String local = trimmed.substring(0, at);
        String domain = trimmed.substring(at + 1);
        if (local.length() <= 2) {
            return "**@" + domain;
        }
        return local.substring(0, 2) + "***@" + domain;
    }
}
