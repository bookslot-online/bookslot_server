package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.LocalDate;

@Getter
@Setter
@Accessors(chain = true)
public class ShopAnalyticsDayBucketDTO {
    private LocalDate day;
    private long revenueCents;
    private long ordersCount;
    /** Average duration in seconds for the day bucket; used for courier delivery-time charts. */
    private Double avgSeconds;
}
