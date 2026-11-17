package com.panasiuk.pidkati.model.shop;

/** Staff-facing customer account completeness for venue phone-order lookup. */
public enum VenueCustomerAccountStatus {
    /** No registered account for this phone. */
    NONE,
    /** Phone-only account created by venue staff — customer must complete via SMS invite. */
    PHONE_ONLY,
    /** Customer can sign in (password and/or OAuth) and see orders. */
    COMPLETE
}
