package com.panasiuk.pidkati.common.model;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@Builder(toBuilder = true)
public class Address implements Serializable {

    /**
     * If false, this address shall not be used for new references and objects
     */
    @Builder.Default
    private boolean valid = true;

    /**
     * Additional information that can describe meaning or use of the address. Ex. Subsidiary in Town
     */
    private String description;


    /**
     * First Name Line on the address label used for delivery
     */
    private String name1;

    /**
     * Second Name Line on the address label used for delivery
     */
    private String name2;

    /**
     * Street (without numbers)
     */
    private String street;

    /**
     * Main street number - use for the main or if only one street number is available
     */
    private String streetNumber1;

    /**
     * Secondary street number - typically a part of the number after slash
     */
    private String streetNumber2;

    /**
     * City/Town
     */
    @NotBlank
    private String city;

    /**
     * Optional code of the city as used in the local registry
     */
    private String cityRegisterCode;

    /**
     * City/Town
     */
    private String cityPart;

    /**
     * Optional information about location of the address (subdivision of the Country). Ex. Central Bohemia
     */
    private String region;

    /**
     * Optional code of the region as used in the local registry
     */
    private String regionRegisterCode;

    /**
     * Optional more detailed information about location of the address (subdivision of the Country), Ex. Znojmo
     */
    private String district;

    /**
     * Optional code of the district as used in the local registry
     */
    private String districtRegisterCode;

    /**
     * ZIP Code or Postal Code
     */
    private String postalCode;

    /**
     * Id of the country from the Countries API (ISO 3166-1 alpha-2)
     */
    @NotBlank
    private String countryId;

    /**
     * True if address is outside the country of the system company
     */
    @Builder.Default
    private boolean foreign = false;

    /**
     * Code from the national register of addresses if applicable
     */
    private String registerCode;


}
