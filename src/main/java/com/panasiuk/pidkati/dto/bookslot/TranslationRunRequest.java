package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class TranslationRunRequest {

    private String retranslatePolicy;
    private Boolean rememberRetranslatePolicy;
}