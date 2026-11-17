package com.panasiuk.pidkati.model.shop;

/**
 * Quick-filter tags for sets and rolls catalog pages (aligned with legacy SushiBoss storefront).
 */
public enum ShopProductFilterCategory {
    sets_0_5_kg,
    sets_1_kg,
    sets_1_5_2_kg,
    sets_baked,
    rolls_philadelphia,
    rolls_california,
    rolls_baked,
    rolls_tempura,
    rolls_maki,
    rolls_futomaki,
    /** Prague legacy {@code /rolly-za-99-kc-c207/} — promotional roll lineup (not all 99 Kč). */
    rolls_promo_99,
    /** Prague legacy {@code /zaberi-sam-so-skidkoj-c89/} — promotional price applies on pickup only. */
    sets_pickup_promo
}
