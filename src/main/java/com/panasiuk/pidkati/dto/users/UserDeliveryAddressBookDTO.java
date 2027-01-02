package com.panasiuk.pidkati.dto.users;

import com.panasiuk.pidkati.dto.shop.DeliveryAddressDTO;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class UserDeliveryAddressBookDTO {

    private DeliveryAddressDTO profileAddress;
    private List<UserDeliveryAddressEntryDTO> recentAddresses = new ArrayList<>();
}
