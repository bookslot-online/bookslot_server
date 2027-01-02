package com.panasiuk.pidkati.config.shop;

import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductCategory;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Canonical quick-filter membership per product id (from praha.sushiboss.cz legacy category pages).
 */
public final class ShopCatalogFilterDefinitions {

    private static final Map<String, List<ShopProductFilterCategory>> BY_PRODUCT_ID = build();

    private ShopCatalogFilterDefinitions() {}

    public static List<ShopProductFilterCategory> forProductId(String productId) {
        if (productId == null || productId.isBlank()) {
            return List.of();
        }
        return BY_PRODUCT_ID.getOrDefault(productId, List.of());
    }

    /** CZ legacy tags, except active BC (Bila Tserkva) sets which follow {@code bc-sets-filter-tags.json}. */
    public static List<ShopProductFilterCategory> forProduct(ShopProduct product) {
        if (product == null || product.getId() == null || product.getId().isBlank()) {
            return List.of();
        }
        List<ShopProductFilterCategory> tags;
        if (product.getCategory() == ShopProductCategory.sets
                && BcSetsFilterTags.isBcCatalogSet(product.getId())) {
            tags = new ArrayList<>(BcSetsFilterTags.forProductId(product.getId()));
        } else if (product.getCategory() == ShopProductCategory.rolls
                && PrahaRollsFilterTags.isCatalogRoll(product.getId())) {
            tags = new ArrayList<>(PrahaRollsFilterTags.forProductId(product.getId()));
        } else {
            tags = new ArrayList<>(forProductId(product.getId()));
        }
        if (PickupPromoSets.isPickupPromo(product.getId())
                && !tags.contains(ShopProductFilterCategory.sets_pickup_promo)) {
            tags.add(ShopProductFilterCategory.sets_pickup_promo);
        }
        return List.copyOf(tags);
    }

    private static Map<String, List<ShopProductFilterCategory>> build() {
        Map<String, List<ShopProductFilterCategory>> map = new HashMap<>();

        // Sets 0.5 kg — https://praha.sushiboss.cz/sety/sety-0-5-kg-c57c71/
        tag(map, "set_pecenaTrojka", ShopProductFilterCategory.sets_0_5_kg, ShopProductFilterCategory.sets_baked);
        tag(map, "set_proPar", ShopProductFilterCategory.sets_0_5_kg);
        tag(map, "set_horkyHot", ShopProductFilterCategory.sets_0_5_kg, ShopProductFilterCategory.sets_baked);
        tag(map, "set_horkySet", ShopProductFilterCategory.sets_0_5_kg);
        tag(map, "set_makiPaki", ShopProductFilterCategory.sets_0_5_kg);
        tag(map, "set_philadelphia5050", ShopProductFilterCategory.sets_0_5_kg);
        tag(map, "set_philadelphiaMini", ShopProductFilterCategory.sets_0_5_kg);
        tag(map, "set_rande", ShopProductFilterCategory.sets_0_5_kg);
        tag(map, "set_sushiBoxMagic", ShopProductFilterCategory.sets_0_5_kg);
        tag(map, "set_sushiBoxPro2", ShopProductFilterCategory.sets_0_5_kg);

        // Sets 1 kg — https://praha.sushiboss.cz/sety/sety-1-kg-c57c72/
        tag(map, "set_doubleFish", ShopProductFilterCategory.sets_1_kg);
        tag(map, "set_chillVibe1kg", ShopProductFilterCategory.sets_1_kg);
        tag(map, "set_sushiSigma", ShopProductFilterCategory.sets_1_kg);
        tag(map, "set_zapecenyBeachBox12kg", ShopProductFilterCategory.sets_1_kg, ShopProductFilterCategory.sets_baked);
        tag(map, "set_lotsOfFish11kg", ShopProductFilterCategory.sets_1_kg);
        tag(map, "set_sushiPraha15kg", ShopProductFilterCategory.sets_1_kg, ShopProductFilterCategory.sets_baked);
        tag(map, "set_fishFila1kg", ShopProductFilterCategory.sets_1_kg);
        tag(map, "set_polibMe", ShopProductFilterCategory.sets_1_kg);
        tag(map, "set_dovolena", ShopProductFilterCategory.sets_1_kg);
        tag(map, "set_pekelny", ShopProductFilterCategory.sets_1_kg, ShopProductFilterCategory.sets_baked);
        tag(map, "set_filaWow", ShopProductFilterCategory.sets_1_kg);
        tag(map, "set_srpen12kgDarekRollZdarma", ShopProductFilterCategory.sets_1_kg);

        // Sets 1.5–2 kg — https://praha.sushiboss.cz/sety/sety-1-5-2-kg-c57c73/
        tag(map, "set_summerBox15kgRollZdarma", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_velkaParta2kg", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_filaVTrendu15kg", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_teplaVecere14kg", ShopProductFilterCategory.sets_1_5_2_kg, ShopProductFilterCategory.sets_baked);
        tag(map, "set_myQueen16kg", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_philadelphia", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_rodinnyCas19kg", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_hotFila", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_slavnostni2kg", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_bossParty2kg", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_hotRollParty13kg", ShopProductFilterCategory.sets_1_5_2_kg, ShopProductFilterCategory.sets_baked);
        tag(map, "set_slunecniPhiladelphia13kg", ShopProductFilterCategory.sets_1_5_2_kg);
        tag(map, "set_gigantello25kg", ShopProductFilterCategory.sets_1_5_2_kg, ShopProductFilterCategory.sets_baked);
        tag(map, "set_vyhodnaNabidka2kg", ShopProductFilterCategory.sets_1_5_2_kg, ShopProductFilterCategory.sets_baked);

        // Baked sets — https://praha.sushiboss.cz/sety/zapecene-sety-c57c74/
        // (set_zapecenyBeachBox12kg, set_sushiPraha15kg, set_teplaVecere14kg, set_pecenaTrojka, set_horkyHot,
        //  set_pekelny, set_gigantello25kg, set_vyhodnaNabidka2kg already tagged)

        // Philadelphia rolls — https://praha.sushiboss.cz/roll/philadelphia-rolls-c18c77/
        tag(map, "roll_lazyMangoMix", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_alaskaShrimp", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_philadelphia", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_philadelphiaClassic", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_philadelphiaEel", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_philadelphiaTuna", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_krevetaCrunchMix", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_philadelphiaTunaClassic", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_philaSurimi", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_alaskaCrunchMangoCucumber", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_kralovna", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_lazyLosos", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_philadelphiaSesame", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_lazyTeriyaki", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_philadelphiaLux", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_vulkanWhite", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_avocadoFriedSalmon", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_filaCrunchMangoAvocado", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_vulkanLosos", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_avocadoShrimp", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_cucumberFriedSalmonMango", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_dvaSyry", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_philadelphiaTeriyaki", ShopProductFilterCategory.rolls_philadelphia);
        tag(map, "roll_tunaTeriyakiLosos", ShopProductFilterCategory.rolls_philadelphia);

        // California rolls — https://praha.sushiboss.cz/roll/california-rolls-c18c196/
        tag(map, "roll_letni", ShopProductFilterCategory.rolls_california);
        tag(map, "roll_californiaMasago", ShopProductFilterCategory.rolls_california);
        tag(map, "roll_aljasky", ShopProductFilterCategory.rolls_california);
        tag(map, "roll_californiaSesame", ShopProductFilterCategory.rolls_california);
        tag(map, "roll_dvaSyryChicken", ShopProductFilterCategory.rolls_california);
        tag(map, "roll_teriyakiAssorti", ShopProductFilterCategory.rolls_california);

        // Baked rolls — https://praha.sushiboss.cz/roll/zapecene-rolls-c18c25/
        tag(map, "roll_bakedKrabRoll", ShopProductFilterCategory.rolls_baked);
        tag(map, "roll_pecenaSopkaTuna", ShopProductFilterCategory.rolls_baked);
        tag(map, "roll_hotAyashi", ShopProductFilterCategory.rolls_baked);
        tag(map, "roll_hotItaliano", ShopProductFilterCategory.rolls_baked);
        tag(map, "roll_hotSyrova", ShopProductFilterCategory.rolls_baked);
        tag(map, "roll_pecenaPhiladelphiaShrimp", ShopProductFilterCategory.rolls_baked);
        tag(map, "roll_pecenaPhiladelphiaShrimp229", ShopProductFilterCategory.rolls_baked);
        tag(map, "roll_pecenyCheeseRoll", ShopProductFilterCategory.rolls_baked);
        tag(map, "roll_pecenySmetanovyRoll", ShopProductFilterCategory.rolls_baked);

        // Tempura rolls — https://praha.sushiboss.cz/roll/tempura-rolls-c18c86/
        tag(map, "roll_linyTempura", ShopProductFilterCategory.rolls_tempura);
        tag(map, "roll_tunaTempura", ShopProductFilterCategory.rolls_tempura);
        tag(map, "roll_teriyakiTempura", ShopProductFilterCategory.rolls_tempura);
        tag(map, "roll_californiaTempura", ShopProductFilterCategory.rolls_tempura);
        tag(map, "roll_firemniTempura", ShopProductFilterCategory.rolls_tempura);
        tag(map, "roll_bossTempura", ShopProductFilterCategory.rolls_tempura);

        // Maki rolls — https://praha.sushiboss.cz/roll/maki-rolls-c18c76/
        tag(map, "roll_miniFilo", ShopProductFilterCategory.rolls_maki);
        tag(map, "roll_miniLetni", ShopProductFilterCategory.rolls_maki);
        tag(map, "roll_miniAvocado", ShopProductFilterCategory.rolls_maki);
        tag(map, "roll_miniCheese", ShopProductFilterCategory.rolls_maki);
        tag(map, "roll_miniEel", ShopProductFilterCategory.rolls_maki);
        tag(map, "roll_miniSalmon", ShopProductFilterCategory.rolls_maki);
        tag(map, "roll_miniCucumber", ShopProductFilterCategory.rolls_maki);
        tag(map, "roll_miniTuna", ShopProductFilterCategory.rolls_maki);
        tag(map, "roll_miniTeriyaki", ShopProductFilterCategory.rolls_maki);

        // Futomaki rolls — https://praha.sushiboss.cz/roll/futomaki-rolls-c18c197/
        tag(map, "roll_futomakiSalmon", ShopProductFilterCategory.rolls_futomaki);
        tag(map, "roll_futomakiTuna", ShopProductFilterCategory.rolls_futomaki);
        tag(map, "roll_futomakiShrimpTempuraMango", ShopProductFilterCategory.rolls_futomaki);
        tag(map, "roll_kremovaRoladaTeriyaki", ShopProductFilterCategory.rolls_futomaki);

        return Map.copyOf(map);
    }

    private static void tag(Map<String, List<ShopProductFilterCategory>> map, String productId, ShopProductFilterCategory... categories) {
        List<ShopProductFilterCategory> existing = map.computeIfAbsent(productId, ignored -> new ArrayList<>());
        for (ShopProductFilterCategory category : categories) {
            if (!existing.contains(category)) {
                existing.add(category);
            }
        }
    }
}
