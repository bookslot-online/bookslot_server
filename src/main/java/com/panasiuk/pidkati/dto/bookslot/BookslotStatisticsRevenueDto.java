package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class BookslotStatisticsRevenueDto {
    private String currency;
    private long confirmedRevenueMinor;
    private int confirmedCount;
    private long averageTicketMinor;
}
