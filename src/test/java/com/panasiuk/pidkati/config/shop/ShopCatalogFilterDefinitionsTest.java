package com.panasiuk.pidkati.config.shop;

import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductCategory;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShopCatalogFilterDefinitionsTest {

    @Test
    void bcSetsUseBcCategoryPagesNotCzechDefaults() {
        ShopProduct doubleFish = set("set_doubleFish", 966);
        assertThat(ShopCatalogFilterDefinitions.forProduct(doubleFish))
                .containsExactly(ShopProductFilterCategory.sets_1_kg);

        ShopProduct magic = set("set_sushiBoxMagic", 857);
        assertThat(ShopCatalogFilterDefinitions.forProduct(magic))
                .containsExactly(ShopProductFilterCategory.sets_0_5_kg);

        ShopProduct hot = set("set_horkyHot", 773);
        assertThat(ShopCatalogFilterDefinitions.forProduct(hot))
                .containsExactly(
                        ShopProductFilterCategory.sets_0_5_kg, ShopProductFilterCategory.sets_baked);
    }

    @Test
    void bcSetsOnlyOnAllMenuHaveNoQuickFilterTags() {
        ShopProduct kajfovyi = set("set_kajfovyi", 940);
        assertThat(ShopCatalogFilterDefinitions.forProduct(kajfovyi)).isEmpty();
    }

    @Test
    void nonBcSetsKeepCzechLegacyTags() {
        ShopProduct sigma = set("set_sushiSigma", 1290);
        assertThat(ShopCatalogFilterDefinitions.forProduct(sigma))
                .containsExactly(ShopProductFilterCategory.sets_1_kg);
    }

    @Test
    void pickupPromoSetsTaggedFromLegacyCategoryPage() {
        ShopProduct chill = set("set_chillVibe1kg", 984);
        assertThat(ShopCatalogFilterDefinitions.forProduct(chill))
                .contains(ShopProductFilterCategory.sets_pickup_promo, ShopProductFilterCategory.sets_1_kg);

        ShopProduct zabery = set("set_zaberySam", 985);
        assertThat(ShopCatalogFilterDefinitions.forProduct(zabery))
                .containsExactly(ShopProductFilterCategory.sets_pickup_promo);
    }

    @Test
    void pragueRollsPromo99TagFromLegacyCategoryPage() {
        ShopProduct assorti = roll("roll_teriyakiAssorti", 240);
        assertThat(ShopCatalogFilterDefinitions.forProduct(assorti))
                .contains(ShopProductFilterCategory.rolls_promo_99);
    }

    @Test
    void pragueRollsUseScrapedCategoryTagsNotStaleJavaDefaults() {
        ShopProduct fila = roll("roll_lazyMangoMix", 262);
        assertThat(ShopCatalogFilterDefinitions.forProduct(fila))
                .contains(ShopProductFilterCategory.rolls_philadelphia);

        ShopProduct dva = roll("roll_dvaSyryChicken", 276);
        assertThat(ShopCatalogFilterDefinitions.forProduct(dva))
                .contains(ShopProductFilterCategory.rolls_california);

        ShopProduct inactive = roll("roll_letni", 235);
        assertThat(ShopCatalogFilterDefinitions.forProduct(inactive))
                .contains(ShopProductFilterCategory.rolls_california);
    }

    private static ShopProduct roll(String id, int grams) {
        return new ShopProduct()
                .setId(id)
                .setCategory(ShopProductCategory.rolls)
                .setWeightGrams(grams);
    }

    private static ShopProduct set(String id, int grams) {
        return new ShopProduct()
                .setId(id)
                .setCategory(ShopProductCategory.sets)
                .setWeightGrams(grams);
    }
}
