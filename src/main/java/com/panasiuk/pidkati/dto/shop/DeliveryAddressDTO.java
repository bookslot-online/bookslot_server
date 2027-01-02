package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DeliveryAddressDTO {

    @NotBlank
    @Size(max = 300)
    private String line1;

    @Size(max = 200)
    private String line2;

    @Size(max = 120)
    private String city;

    @Size(max = 32)
    private String postalCode;

    /** ISO country code or short label; defaults to CZ server-side if blank. */
    @Size(max = 80)
    private String country;

    @Size(max = 500)
    private String note;

    /** Geo coordinates from Google Places autocomplete, used to compute delivery fees. */
    private Double latitude;
    private Double longitude;

    @Size(max = 300)
    private String placeId;
}
