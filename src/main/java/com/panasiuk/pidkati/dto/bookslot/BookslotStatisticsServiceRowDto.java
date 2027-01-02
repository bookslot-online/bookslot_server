package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class BookslotStatisticsServiceRowDto {
    private String treatmentId;
    private String title;
    private int confirmedCount;
    private long confirmedRevenueMinor;
    private String currency;
}
