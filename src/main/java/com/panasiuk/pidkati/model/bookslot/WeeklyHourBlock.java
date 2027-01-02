package com.panasiuk.pidkati.model.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class WeeklyHourBlock {
    private int dayOfWeek;
    private String opensAt;
    private String closesAt;
    private boolean closed;
}