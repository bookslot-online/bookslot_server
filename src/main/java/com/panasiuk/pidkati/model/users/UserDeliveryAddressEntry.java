package com.panasiuk.pidkati.model.users;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.time.Instant;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
public class UserDeliveryAddressEntry {

    private String id;
    private Instant lastUsedAt;
    private String line1;
    private String line2;
    private String city;
    private String postalCode;
    private String country;
    private String note;
    private Double latitude;
    private Double longitude;
    private String placeId;
    private boolean primary;
}
