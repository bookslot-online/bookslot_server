package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class OwnerCopyLocaleTranslateFieldDto {
    private String id;
    private String role;
    private String sourceText;
}