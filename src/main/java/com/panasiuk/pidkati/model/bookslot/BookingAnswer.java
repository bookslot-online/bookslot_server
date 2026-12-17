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
public class BookingAnswer {
    private String questionId;
    private Map<String, String> promptByLocale = new LinkedHashMap<>();
    private String answer;
}
