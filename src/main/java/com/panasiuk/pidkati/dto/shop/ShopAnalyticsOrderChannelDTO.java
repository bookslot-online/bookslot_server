package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class ShopAnalyticsOrderChannelDTO {
    /** Orders created in the selected period via this channel (non-draft). */
    private long ordersCreatedCount;
    /** Sum of order totals at creation time. */
    private long totalRevenueCents;
    /** Orders from this channel created in the period that are now cancelled. */
    private long cancelledCount;
    /** Orders from this channel created in the period that are now delivered. */
    private long deliveredCount;
    private List<ShopAnalyticsDayBucketDTO> ordersByDay = new ArrayList<>();
}
