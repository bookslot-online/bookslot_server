package com.panasiuk.pidkati.model.shop;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
public class ShopDeliveryAddressSnapshot {

    private String line1;
    private String line2;
    private String city;
    private String postalCode;
    private String country;
    private String note;
    private Double latitude;
    private Double longitude;
    private String placeId;
}
