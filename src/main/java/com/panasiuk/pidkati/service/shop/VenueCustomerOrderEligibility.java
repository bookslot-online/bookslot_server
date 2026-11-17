package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.VenueCustomerOrderBlockReason;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class VenueCustomerOrderEligibility {

    private final boolean eligible;
    private final VenueCustomerOrderBlockReason blockReason;
    /** Days remaining in an active card-only ban; only set for {@link VenueCustomerOrderBlockReason#UNPAID_DELIVERY_BAN}. */
    private final Integer banDaysLeft;

    public static VenueCustomerOrderEligibility eligible() {
        return new VenueCustomerOrderEligibility(true, null, null);
    }

    public static VenueCustomerOrderEligibility blocked(VenueCustomerOrderBlockReason reason) {
        return new VenueCustomerOrderEligibility(false, reason, null);
    }

    public static VenueCustomerOrderEligibility banned(int banDaysLeft) {
        return new VenueCustomerOrderEligibility(false, VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN, banDaysLeft);
    }
}
