package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class BookslotStatisticsDayDto {
    private String date;
    private int confirmedCount;
    private long confirmedRevenueMinor;
}
