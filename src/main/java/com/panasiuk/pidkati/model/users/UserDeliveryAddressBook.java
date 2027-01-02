package com.panasiuk.pidkati.model.users;

import com.panasiuk.pidkati.model.shop.ShopDeliveryAddressSnapshot;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "user_delivery_address_books")
public class UserDeliveryAddressBook {

    @Id
    private String userLogin;

    private ShopDeliveryAddressSnapshot profileAddress;

    private List<UserDeliveryAddressEntry> recentAddresses = new ArrayList<>();
}
