package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
public class UpdateVenueOrderFulfillmentRequestDTO {

    @NotNull
    private ShopFulfillmentChannel fulfillmentChannel;

    /**
     * When {@code true}, the order is as-soon-as-possible ({@code desiredReadyAt} is cleared).
     * When {@code false}, {@link #desiredReadyAt} is required and validated.
     */
    @NotNull
    private Boolean asap;

    private Instant desiredReadyAt;

    /** Required for delivery; pickup location snapshot is optional. */
    @Valid
    private DeliveryAddressDTO deliveryAddress;

    /** Quoted or cashier-overridden fee; forced to {@code 0} for pickup. */
    private Long deliveryFeeCents;
}
