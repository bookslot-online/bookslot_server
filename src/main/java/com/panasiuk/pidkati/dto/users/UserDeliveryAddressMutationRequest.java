package com.panasiuk.pidkati.dto.users;

import com.panasiuk.pidkati.dto.shop.DeliveryAddressDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class UserDeliveryAddressMutationRequest {

    @Valid
    @NotNull
    private DeliveryAddressDTO address;

    /** When true, this address becomes the sole primary address. Ignored for the first address (always primary). */
    private Boolean primary;
}
