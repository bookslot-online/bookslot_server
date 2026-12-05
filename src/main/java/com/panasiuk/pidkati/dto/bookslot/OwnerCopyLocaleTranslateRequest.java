package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class OwnerCopyLocaleTranslateRequest {
    private String sourceLocale;
    private String targetLocale;
    private String retranslatePolicy;
    private Boolean rememberRetranslatePolicy;
    private Map<String, List<String>> manualLocalesByField;
    private List<OwnerCopyLocaleTranslateFieldDto> fields;
}