package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
public class OwnerCopyLocaleTranslateResponse {
    private Map<String, String> valuesByField;
}