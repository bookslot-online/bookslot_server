package com.panasiuk.pidkati.dto.users;

import com.panasiuk.pidkati.model.shop.VenueCustomerAccountStatus;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class PhoneOrderInviteValidateResponseDTO {

    private String firstName;
    private String lastName;
    private String phoneMasked;
    private String orderId;
    private VenueCustomerAccountStatus accountStatus;
}
