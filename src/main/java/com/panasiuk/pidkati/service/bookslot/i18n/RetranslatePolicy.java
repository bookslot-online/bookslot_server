package com.panasiuk.pidkati.service.bookslot.i18n;

import org.apache.commons.lang3.StringUtils;

public enum RetranslatePolicy {
    REPLACE_AUTO,
    KEEP_MANUAL;

    public static RetranslatePolicy parse(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        return RetranslatePolicy.valueOf(value.trim());
    }
}