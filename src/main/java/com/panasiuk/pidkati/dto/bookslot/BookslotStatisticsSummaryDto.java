package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class BookslotStatisticsSummaryDto {
    private String from;
    private String to;
    private String timezone;
    private int visitCount;
    private int pendingCount;
    private int confirmedCount;
    private int cancelledCount;
    private int noShowCount;
    private int noShowPercent;
    private int cancellationPercent;
    private List<BookslotStatisticsRevenueDto> revenueByCurrency = new ArrayList<>();
    private int bookedMinutesConfirmed;
    private int newPatronCount;
    private int returningPatronCount;
    private List<BookslotStatisticsServiceRowDto> byService = new ArrayList<>();
    private List<Integer> byWeekday = new ArrayList<>();
    private List<BookslotStatisticsDayDto> byDay = new ArrayList<>();
    private String byDayCurrency;
}
