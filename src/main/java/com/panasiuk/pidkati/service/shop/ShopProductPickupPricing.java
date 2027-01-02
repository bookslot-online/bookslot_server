package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;

/** Resolves catalog unit price for pickup-promo sets ({@code priceCents} at pickup, {@code compareAtCents} on delivery). */
public final class ShopProductPickupPricing {

    private ShopProductPickupPricing() {}

    public static boolean isPickupPromoProduct(ShopProduct product) {
        if (product == null) {
            return false;
        }
        return product.getFilterCategories() != null
                && product.getFilterCategories().contains(ShopProductFilterCategory.sets_pickup_promo);
    }

    public static long resolveBaseUnitPriceCents(ShopProduct product, ShopFulfillmentChannel channel) {
        if (product == null) {
            throw new IllegalArgumentException("Product is required");
        }
        if (!isPickupPromoProduct(product)) {
            return product.getPriceCents();
        }
        ShopFulfillmentChannel resolved =
                channel != null ? channel : ShopFulfillmentChannel.DELIVERY;
        if (resolved.isPickup()) {
            return product.getPriceCents();
        }
        Long compare = product.getCompareAtCents();
        if (compare != null && compare > product.getPriceCents()) {
            return compare;
        }
        return product.getPriceCents();
    }
}
