package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShopProductPickupPricingTest {

    @Test
    void pickupPromoUsesPromoPriceOnPickupAndCompareAtOnDelivery() {
        ShopProduct chill = new ShopProduct()
                .setId("set_chillVibe1kg")
                .setPriceCents(45900)
                .setCompareAtCents(55900L)
                .setFilterCategories(List.of(ShopProductFilterCategory.sets_pickup_promo));
        assertThat(ShopProductPickupPricing.resolveBaseUnitPriceCents(chill, ShopFulfillmentChannel.PICKUP))
                .isEqualTo(45900);
        assertThat(ShopProductPickupPricing.resolveBaseUnitPriceCents(chill, ShopFulfillmentChannel.DELIVERY))
                .isEqualTo(55900);
    }

    @Test
    void regularProductIgnoresFulfillmentChannel() {
        ShopProduct sigma = new ShopProduct().setId("set_sushiSigma").setPriceCents(74900).setCompareAtCents(98900L);
        assertThat(ShopProductPickupPricing.resolveBaseUnitPriceCents(sigma, ShopFulfillmentChannel.PICKUP))
                .isEqualTo(74900);
        assertThat(ShopProductPickupPricing.resolveBaseUnitPriceCents(sigma, ShopFulfillmentChannel.DELIVERY))
                .isEqualTo(74900);
    }
}
