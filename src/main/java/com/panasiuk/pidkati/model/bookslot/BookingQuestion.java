package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@EqualsAndHashCode
@Accessors(chain = true)
public class BookingQuestion {
    private String id;
    private Map<String, String> promptByLocale = new LinkedHashMap<>();
    private boolean required;
}
