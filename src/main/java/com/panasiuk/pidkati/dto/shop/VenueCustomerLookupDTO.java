package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.dto.users.UserDeliveryAddressBookDTO;
import com.panasiuk.pidkati.model.shop.VenueCustomerAccountStatus;
import com.panasiuk.pidkati.model.shop.VenueCustomerOrderBlockReason;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * Staff-facing customer lookup result: the account profile plus the customer's
 * saved delivery address book, so the phone-order form can be pre-filled.
 */
@Getter
@Setter
@Accessors(chain = true)
public class VenueCustomerLookupDTO {

    private String login;
    private String phone;
    private String firstName;
    private String lastName;
    /** Account's saved interface language (uk, en, cs, …) so the phone-order form can pre-select it. */
    private String locale;
    private UserDeliveryAddressBookDTO addressBook;
    private VenueCustomerAccountStatus accountStatus;
    private boolean orderEligible;
    private VenueCustomerOrderBlockReason blockReason;
    /** Days remaining in an active card-only ban; only set when {@link #blockReason} is {@link VenueCustomerOrderBlockReason#UNPAID_DELIVERY_BAN}. */
    private Integer banDaysLeft;
}
