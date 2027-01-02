package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class BookslotStatisticsExportRowDto {
    private String id;
    private String startsAt;
    private String localDate;
    private String localTime;
    private String status;
    private String guestGivenName;
    private String guestFamilyName;
    private String guestPhone;
    private String treatmentTitle;
    private String treatmentId;
    private int durationMinutes;
    private long priceMinorUnits;
    private String currency;
}
