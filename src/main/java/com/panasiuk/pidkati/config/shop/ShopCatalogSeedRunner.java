package com.panasiuk.pidkati.config.shop;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductCategory;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;
import com.panasiuk.pidkati.repository.shop.ShopProductRepository;
import com.panasiuk.pidkati.service.shop.ShopProductFullTextBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Seeds {@code shop_products} when empty. On every run, inserts any missing additional SKUs and extras, then merges
 * {@code shop-product-names.json} and {@code shop-product-descriptions.json}. Set composition comes from
 * {@code set-content-map.json} via {@link ShopSetContentMigrator} — not from legacy {@code setContentByLocale}.
 */
@Component
@Profile("!test")
@RequiredArgsConstructor
@Slf4j
public class ShopCatalogSeedRunner implements ApplicationRunner {

    /** Sort index of the first drink — must stay equal to the number of non-drink, non-extra rows in {@link #buildAll()}. */
    private static final int SORT_FIRST_DRINK = 6 + 6 + 6 + 4 + 3;

    private static final int DRINK_SKU_COUNT = 8;

    private static final String LEGACY_DRINK_PLACEHOLDER_ID = "drink_placeholder_1";

    private static final String EXTRA_PLACEHOLDER_ID = "extra_placeholder_1";

    /** Standalone /shop/extras catalog — deactivated; product-page add-ons use sortOrder ≥ 1000. */
    private static final List<String> LEGACY_STANDALONE_EXTRA_IDS = List.of(
            "extra_unagiSauce20g",
            "extra_sushiSet",
            "extra_chopsticks",
            "extra_pickledGinger",
            "extra_wasabi10g",
            "extra_soySauce40ml");

    private static final String CANONICAL_NAMES_RESOURCE = "shop-product-names.json";

    private static final String CANONICAL_DESCRIPTIONS_RESOURCE = "shop-product-descriptions.json";

    private static final String ADDITIONAL_PRODUCTS_RESOURCE = "shop-additional-products.json";

    private static final String EXTRAS_SEED_RESOURCE = "shop-extras-seed.json";

    /** Pickup ({@code priceCents}) and delivery ({@code compareAtCents}) — kept in sync with pickup-promo legacy catalog. */
    private static final Map<String, long[]> PICKUP_PROMO_PRICE_CENTS = Map.of(
            "set_chillVibe1kg", new long[] {45900, 55900},
            "set_zaberySam", new long[] {46900, 65900});

    private final ShopProductRepository shopProductRepository;

    private final ObjectMapper objectMapper;

    private final MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (shopProductRepository.count() == 0) {
                List<ShopProduct> seeded = buildAll();
                applyCatalogFiltersAndFullText(seeded);
                shopProductRepository.saveAll(seeded);
                log.info("Seeded shop catalog ({} products)", shopProductRepository.count());
                insertMissingProducts(ADDITIONAL_PRODUCTS_RESOURCE);
                insertMissingProducts(EXTRAS_SEED_RESOURCE);
                mergeCanonicalCopy(CANONICAL_NAMES_RESOURCE, "names");
                mergeCanonicalCopy(CANONICAL_DESCRIPTIONS_RESOURCE, "descriptions");
                syncPickupPromoCatalogPrices();
                syncCatalogFiltersAndFullText();
                return;
            }
            syncCanonicalDrinks();
            syncCanonicalExtras();
            insertMissingProducts(ADDITIONAL_PRODUCTS_RESOURCE);
            insertMissingProducts(EXTRAS_SEED_RESOURCE);
            mergeCanonicalCopy(CANONICAL_NAMES_RESOURCE, "names");
            mergeCanonicalCopy(CANONICAL_DESCRIPTIONS_RESOURCE, "descriptions");
            syncPickupPromoCatalogPrices();
            syncCatalogFiltersAndFullText();
        } catch (DataAccessResourceFailureException e) {
            log.warn(
                    "Shop catalog seed skipped — MongoDB unavailable or TLS mismatch. "
                            + "Local: use URI without TLS, e.g. mongodb://127.0.0.1:27017/?tls=false. Details: {}",
                    e.getMessage());
        }
    }

    private void syncCanonicalDrinks() {
        if (shopProductRepository.existsById(LEGACY_DRINK_PLACEHOLDER_ID)) {
            shopProductRepository.deleteById(LEGACY_DRINK_PLACEHOLDER_ID);
            log.info("Removed legacy drink placeholder {}", LEGACY_DRINK_PLACEHOLDER_ID);
        }
        shopProductRepository.saveAll(buildDrinks(SORT_FIRST_DRINK));
        log.info("Upserted canonical drink catalog ({} products)", DRINK_SKU_COUNT);
    }

    private void syncCanonicalExtras() {
        if (shopProductRepository.existsById(EXTRA_PLACEHOLDER_ID)) {
            shopProductRepository.deleteById(EXTRA_PLACEHOLDER_ID);
            log.info("Removed legacy extra placeholder {}", EXTRA_PLACEHOLDER_ID);
        }
        int deactivated = 0;
        for (String id : LEGACY_STANDALONE_EXTRA_IDS) {
            Optional<ShopProduct> row = shopProductRepository.findById(id);
            if (row.isEmpty()) {
                continue;
            }
            ShopProduct product = row.get();
            if (product.isActive()) {
                product.setActive(false);
                shopProductRepository.save(product);
                deactivated++;
            }
        }
        log.info("Standalone doplňky catalog disabled ({} SKUs deactivated)", deactivated);
    }

    /**
     * Inserts catalog rows from a classpath JSON array when the id is not already in Mongo.
     */
    private void insertMissingProducts(String resourceName) {
        List<ShopProduct> rows = loadProductList(resourceName);
        if (rows.isEmpty()) {
            return;
        }
        int inserted = 0;
        for (ShopProduct product : rows) {
            if (product.getId() == null || shopProductRepository.existsById(product.getId())) {
                continue;
            }
            if (product.getNames() == null) {
                product.setNames(new LinkedHashMap<>());
            }
            if (product.getDescriptions() == null) {
                product.setDescriptions(new LinkedHashMap<>());
            }
            shopProductRepository.save(product);
            inserted++;
        }
        log.info("Inserted {} missing catalog rows from {}", inserted, resourceName);
    }

    private void syncPickupPromoCatalogPrices() {
        int updated = 0;
        for (Map.Entry<String, long[]> entry : PICKUP_PROMO_PRICE_CENTS.entrySet()) {
            Optional<ShopProduct> row = shopProductRepository.findById(entry.getKey());
            if (row.isEmpty()) {
                continue;
            }
            long pickup = entry.getValue()[0];
            long delivery = entry.getValue()[1];
            ShopProduct product = row.get();
            boolean changed = product.getPriceCents() != pickup
                    || !Objects.equals(product.getCompareAtCents(), delivery)
                    || !product.isActive();
            if (!changed) {
                continue;
            }
            product.setPriceCents(pickup);
            product.setCompareAtCents(delivery);
            product.setActive(true);
            shopProductRepository.save(product);
            updated++;
        }
        if (updated > 0) {
            log.info("Synced pickup-promo catalog prices for {} product(s)", updated);
        }
    }

    private List<ShopProduct> loadProductList(String resourceName) {
        ClassPathResource resource = new ClassPathResource(resourceName);
        if (!resource.exists()) {
            log.warn("{} not found on classpath; skipping", resourceName);
            return List.of();
        }
        try (InputStream is = resource.getInputStream()) {
            List<ShopProduct> rows = objectMapper.readValue(is, new TypeReference<List<ShopProduct>>() {});
            return rows != null ? rows : List.of();
        } catch (IOException ex) {
            log.warn("Could not read {}: {}", resourceName, ex.getMessage());
            return List.of();
        }
    }

    private void mergeCanonicalCopy(String resourceName, String field) {
        ClassPathResource resource = new ClassPathResource(resourceName);
        if (!resource.exists()) {
            log.warn("{} not found on classpath; skipping {} merge", resourceName, field);
            return;
        }
        try (InputStream is = resource.getInputStream()) {
            Map<String, Map<String, String>> byProductId =
                    objectMapper.readValue(is, new TypeReference<Map<String, Map<String, String>>>() {});
            int updated = 0;
            for (Map.Entry<String, Map<String, String>> e : byProductId.entrySet()) {
                if (!shopProductRepository.existsById(e.getKey())) {
                    continue;
                }
                var writeResult = mongoTemplate.updateFirst(
                        Query.query(Criteria.where("_id").is(e.getKey())),
                        new Update().set(field, e.getValue()),
                        ShopProduct.class);
                if (writeResult.getMatchedCount() == 0) {
                    log.warn("{} merge: MongoDB matched no document for _id={}", field, e.getKey());
                    continue;
                }
                updated++;
            }
            log.info("Merged canonical shop {} for {} catalog rows", field, updated);
        } catch (IOException ex) {
            log.warn("Could not read {}: {}", resourceName, ex.getMessage());
        }
    }

    private void syncCatalogFiltersAndFullText() {
        int updated = 0;
        for (ShopProduct product : shopProductRepository.findAll()) {
            List<ShopProductFilterCategory> categories = ShopCatalogFilterDefinitions.forProduct(product);
            product.setFilterCategories(new ArrayList<>(categories));
            product.setFullText(ShopProductFullTextBuilder.build(product));
            shopProductRepository.save(product);
            updated++;
        }
        log.info("Synced catalog filter tags and fullText for {} products", updated);
    }

    private static void applyCatalogFiltersAndFullText(List<ShopProduct> products) {
        for (ShopProduct product : products) {
            List<ShopProductFilterCategory> categories = ShopCatalogFilterDefinitions.forProduct(product);
            product.setFilterCategories(new ArrayList<>(categories));
            product.setFullText(ShopProductFullTextBuilder.build(product));
        }
    }

    static List<ShopProduct> buildAll() {
        List<ShopProduct> list = new ArrayList<>();
        int sort = 0;
        // Migrated legacy sets first — sortOrder matches _migration-order.json (user submission order).
        list.add(p("set_ahojLetoDarek", ShopProductCategory.sets, sort++, 1216, 66900, 86700L, "/images/products/sets/set_ahoj_leto_darek.jpg", "Сет «Привіт, літо» + подарунок", true));
        list.add(p("roll_bakedKrabRoll", ShopProductCategory.rolls, sort++, 285, 15900, null, "/images/products/rolls/roll_baked_krab_roll.jpg", "Запечений рол з крабом", true));
        list.add(p("set_summerBox15kgRollZdarma", ShopProductCategory.sets, sort++, 1514, 79900, 94700L, "/images/products/sets/set_summer_box_15kg_roll_zdarma.jpg", "Літній бокс 1,5 кг + безкоштовний рол", true));
        list.add(p("set_cervna13kg", ShopProductCategory.sets, sort++, 1275, 64900, 82500L, "/images/products/sets/set_cervna_13kg.jpg", "Сет суші червень 1,3 кг", true));
        list.add(p("set_chillVibe1kg", ShopProductCategory.sets, sort++, 984, 45900, 55900L, "/images/products/sets/set_chill_vibe_1kg.jpg", "Сет «Спокійний вайб» 1 кг", true));
        list.add(p("set_zapecenyBeachBox12kg", ShopProductCategory.sets, sort++, 1250, 69900, 89900L, "/images/products/sets/set_zapeceny_beach_box_12kg.jpg", "Запечений сет «Пляжний бокс» 1,2 кг", true));
        list.add(p("set_sushiRybiLiga", ShopProductCategory.sets, sort++, 1121, 57900, 80900L, "/images/products/sets/set_sushi_rybi_liga.jpg", "Сет суші «Рибна ліга»", true));
        list.add(p("set_sushiBoxMagic", ShopProductCategory.sets, sort++, 857, 57900, null, "/images/products/sets/set_sushi_box_magic.jpg", "Сет «Чарівний бокс»", true));
        list.add(p("set_lotsOfFish11kg", ShopProductCategory.sets, sort++, 1069, 74900, 89900L, "/images/products/sets/set_lots_of_fish_11kg.jpg", "Сет суші «Багато риби» 1,1 кг", true));
        list.add(p("set_filaVTrendu15kg", ShopProductCategory.sets, sort++, 1488, 79900, null, "/images/products/sets/set_fila_v_trendu_15kg.jpg", "Сет «Fila в тренді» 1,5 кг", true));
        list.add(p("set_proVsedniDen13kg", ShopProductCategory.sets, sort++, 1318, 72900, null, "/images/products/sets/set_pro_vsedni_den_13kg.jpg", "Сет суші «На будень» 1,3 кг", true));
        list.add(p("set_philaBoomBox", ShopProductCategory.sets, sort++, 1007, 72900, 95900L, "/images/products/sets/set_phila_boom_box.jpg", "Сет «Phila бум-бокс»", true));
        list.add(p("set_sushiBoxPro2", ShopProductCategory.sets, sort++, 839, 47900, 70400L, "/images/products/sets/set_sushi_box_pro_2.jpg", "Сет «Бокс на двох»", true));
        list.add(p("set_lava12kg", ShopProductCategory.sets, sort++, 1212, 73900, 83900L, "/images/products/sets/set_lava_12kg.jpg", "Сет суші «Лава» 1,2 кг", true));
        list.add(p("set_teplaVecere14kg", ShopProductCategory.sets, sort++, 1307, 69900, 85900L, "/images/products/sets/set_tepla_vecere_14kg.jpg", "Сет суші «Тепла вечеря» 1,4 кг", true));
        list.add(p("set_morskaDobrodruzstvi", ShopProductCategory.sets, sort++, 1292, 89900, 104900L, "/images/products/sets/set_morska_dobrodruzstvi.jpg", "Сет суші «Морські пригоди»", true));
        list.add(p("set_hotFila", ShopProductCategory.sets, sort++, 1985, 99900, null, "/images/products/sets/set_hot_fila.jpg", "Сет суші «Hot Fila»", true));
        list.add(p("set_bossParty2kg", ShopProductCategory.sets, sort++, 1850, 79900, 159900L, "/images/products/sets/set_boss_party_2kg.jpg", "Сет «Boss Party» 2 кг", true));
        list.add(p("set_doubleFish", ShopProductCategory.sets, sort++, 966, 69900, null, "/images/products/sets/set_double_fish.jpg", "Сет суші «Double Fish»"));
        list.add(p("set_sushiSigma", ShopProductCategory.sets, sort++, 1311, 74900, 98900L, "/images/products/sets/set_sushi_sigma.jpg", "Сет суші «Sushi Sigma» 1,3 кг"));
        list.add(p("set_velkaParta2kg", ShopProductCategory.sets, sort++, 1957, 109900, 122000L, "/images/products/sets/set_velka_parta_2kg.jpg", "Сет «Велика компанія» 2 кг"));
        list.add(p("set_sushiSada1kgProRelaxaci", ShopProductCategory.sets, sort++, 991, 59900, null, "/images/products/sets/set_sushi_sada_1kg_pro_relaxaci.jpg", "Сет суші «Для релаксу» 1 кг"));
        list.add(p("set_pecenaTrojka", ShopProductCategory.sets, sort++, 788, 59900, null, "/images/products/sets/set_pecena_trojka.jpg", "Сет «Запечена трійка»"));
        list.add(p("set_proPar", ShopProductCategory.sets, sort++, 801, 49900, null, "/images/products/sets/set_pro_par.jpg", "Сет «Pro pár»"));
        list.add(p("set_sushiPraha15kg", ShopProductCategory.sets, sort++, 1508, 89900, 109900L, "/images/products/sets/set_sushi_praha_15kg.jpg", "Сет суші «Praha» 1,5 кг"));
        list.add(p("set_fishFila1kg", ShopProductCategory.sets, sort++, 1006, 64900, 130000L, "/images/products/sets/set_fish_fila_1kg.jpg", "Сет «Fish Fila» 1 кг"));
        list.add(p("set_myQueen16kg", ShopProductCategory.sets, sort++, 1607, 95900, null, "/images/products/sets/set_my_queen_16kg.jpg", "Сет «My Queen» 1,6 кг"));
        list.add(p("set_philadelphia", ShopProductCategory.sets, sort++, 1368, 116900, null, "/images/products/sets/set_philadelphia_1_4_kg.jpg", "Сет «Philadelphia» 1,4 кг"));
        list.add(p("set_rodinnyCas19kg", ShopProductCategory.sets, sort++, 1919, 109900, null, "/images/products/sets/set_rodinny_cas_19kg.jpg", "Сет «Родинний час» 1,9 кг"));
        list.add(p("set_horkyHot", ShopProductCategory.sets, sort++, 773, 56900, null, "/images/products/sets/horky_hot_set.jpg", "Сет «Horký Hot»"));
        list.add(p("set_horkySet", ShopProductCategory.sets, sort++, 733, 47900, null, "/images/products/sets/horky_set.jpg", "Сет «Horký»"));
        list.add(p("set_bombastickyVecer21kg", ShopProductCategory.sets, sort++, 2086, 119900, 201000L, "/images/products/sets/set_bombasticky_vecer_21kg.jpg", "Сет «Bombastický večer» 2,1 кг"));
        list.add(p("set_makiPaki", ShopProductCategory.sets, sort++, 450, 29900, null, "/images/products/sets/set_maki_paki.jpg", "Сет «Maki Paki»"));
        list.add(p("set_philadelphia5050", ShopProductCategory.sets, sort++, 779, 49900, null, "/images/products/sets/set_philadelphia_50_50.jpg", "Сет «Philadelphia» 50/50"));
        list.add(p("set_polibMe", ShopProductCategory.sets, sort++, 989, 67900, null, "/images/products/sets/set_polib_me.jpg", "Сет «Полиб мене»"));
        list.add(p("set_sushi2kgHappiness", ShopProductCategory.sets, sort++, 1994, 109900, 139900L, "/images/products/sets/set_sushi_2kg_happiness.jpg", "Сет суші «2 кг щастя»"));
        list.add(p("set_slavnostni2kg", ShopProductCategory.sets, sort++, 2038, 119900, 159900L, "/images/products/sets/set_slavnostni_2kg.jpg", "Сет «Святковий» 2 кг"));
        list.add(p("set_philadelphiaMini", ShopProductCategory.sets, sort++, 721, 52900, null, "/images/products/sets/set_philadelphia_mini.jpg", "Сет «Philadelphia Mini»"));
        list.add(p("set_rande", ShopProductCategory.sets, sort++, 517, 59900, null, "/images/products/sets/set_rande.jpg", "Сет «На побачення»"));
        list.add(p("set_hotRollParty13kg", ShopProductCategory.sets, sort++, 1357, 79900, 92400L, "/images/products/sets/set_hot_roll_party_13kg.jpg", "Сет суші «Hot Roll Party» 1,3 кг", true));

        list.add(p("roll_philadelphia", ShopProductCategory.rolls, sort++, 266, 21900, null, "/images/products/rolls/roll_philadelphia.jpg", "Рол Philadelphia", false));
        list.add(p("roll_philadelphiaEel", ShopProductCategory.rolls, sort++, 276, 33900, null, "/images/products/rolls/roll_philadelphia_s_uhorem.jpg", "Рол Philadelphia з вугрем", false));
        list.add(p("roll_avocadoFriedSalmon", ShopProductCategory.rolls, sort++, 298, 19900, null, "/images/products/rolls/roll_avokado_smazeny_losos.jpg", "Рол Авокадо зі смаженим лососем", true));
        list.add(p("roll_californiaSesame", ShopProductCategory.rolls, sort++, 215, 13900, null, "/images/products/rolls/california_roll_v_sezamu.jpg", "California Roll у кунжуті", false));
        list.add(p("roll_avocadoShrimp", ShopProductCategory.rolls, sort++, 261, 21900, null, "/images/products/rolls/roll_avokado_s_krevetou.jpg", "Рол Авокадо з креветкою", false));
        list.add(p("roll_linyTempura", ShopProductCategory.rolls, sort++, 230, 25900, null, "/images/products/rolls/liny_tempura_roll.jpg", "Рол Líný tempura", true));
        list.add(p("roll_letni", ShopProductCategory.rolls, sort++, 235, 15900, null, "/images/products/rolls/roll_letni.jpg", "Рол Літній", true));
        list.add(p("roll_hotAyashi", ShopProductCategory.rolls, sort++, 281, 19900, null, "/images/products/rolls/roll_hot_ayashi.jpg", "Рол Hot Ayashi", true));
        list.add(p("roll_hotItaliano", ShopProductCategory.rolls, sort++, 281, 22900, null, "/images/products/rolls/roll_hot_italiano.jpg", "Рол Hot Italiano", true));
        list.add(p("roll_hotSyrova", ShopProductCategory.rolls, sort++, 271, 22900, null, "/images/products/rolls/roll_hot_syrova.jpg", "Рол Hot sýrová", true));
        list.add(p("roll_krevetaCrunchMix", ShopProductCategory.rolls, sort++, 274, 19900, null, "/images/products/rolls/roll_kreveta_crunch_mix.jpg", "Рол Kreveta Crunch Mix", true));
        list.add(p("roll_pecenaPhiladelphiaShrimp", ShopProductCategory.rolls, sort++, 300, 16900, null, "/images/products/rolls/roll_pecena_philadelphia_s_krevetami.jpg", "Рол Pečená Philadelphia з креветками", true));
        list.add(p("roll_pecenaPhiladelphiaShrimp229", ShopProductCategory.rolls, sort++, 262, 22900, null, "/images/products/rolls/roll_pecena_philadelphia_s_krevetami_229.jpg", "Рол Pečená Philadelphia з креветками", true));
        list.add(p("roll_philadelphiaTunaClassic", ShopProductCategory.rolls, sort++, 246, 19900, null, "/images/products/rolls/roll_philadelphia_s_tunakem_classic.jpg", "Рол Philadelphia з тунцем classic", true));
        list.add(p("roll_aljasky", ShopProductCategory.rolls, sort++, 245, 19900, null, "/images/products/rolls/roll_aljasky.jpg", "Рол Aljašky", true));
        list.add(p("roll_alaskaCrunchMangoCucumber", ShopProductCategory.rolls, sort++, 284, 22900, null, "/images/products/rolls/roll_alaska_crunch_mango_cucumber.jpg", "Рол Alaska crunch з манго та огірком", true));
        list.add(p("roll_futomakiSalmon", ShopProductCategory.rolls, sort++, 237, 14900, null, "/images/products/rolls/roll_futomaki_s_lososem.jpg", "Футомакі з лососем", true));
        list.add(p("roll_kralovna", ShopProductCategory.rolls, sort++, 346, 26900, null, "/images/products/rolls/roll_kralovna.jpg", "Рол Královna", true));
        list.add(p("roll_futomakiTuna", ShopProductCategory.rolls, sort++, 235, 14900, null, "/images/products/rolls/roll_futomaki_s_tunakem.jpg", "Футомакі з тунцем", true));
        list.add(p("roll_futomakiShrimpTempuraMango", ShopProductCategory.rolls, sort++, 261, 16900, null, "/images/products/rolls/roll_futomaki_s_krevetou_v_tempure_a_mangem.jpg", "Рол Futomaki з креветкою в темпурі та манго", true));
        list.add(p("roll_filaCrunchMangoAvocado", ShopProductCategory.rolls, sort++, 286, 18900, null, "/images/products/rolls/roll_fila_crunch_s_mangem_a_avokadem.jpg", "Рол Fila crunch з манго та авокадо", true));
        list.add(p("roll_tunaTempura", ShopProductCategory.rolls, sort++, 263, 17900, null, "/images/products/rolls/roll_tunak_v_tempure.jpg", "Рол Тунець у темпурі", true));
        list.add(p("roll_cucumberFriedSalmonMango", ShopProductCategory.rolls, sort++, 272, 15900, null, "/images/products/rolls/roll_v_okurce_se_smazenym_lososem_a_mangem.jpg", "Рол в огірку зі смаженим лососем та манго", true));
        list.add(p("roll_teriyakiTempura", ShopProductCategory.rolls, sort++, 260, 15900, null, "/images/products/rolls/roll_teriyaki_v_tempure.jpg", "Рол Teriyaki у темпурі", true));
        list.add(p("roll_miniFilo", ShopProductCategory.rolls, sort++, 90, 12900, null, "/images/products/rolls/mini_roll_filo.jpg", "Mini Roll filo", true));
        list.add(p("roll_miniLetni", ShopProductCategory.rolls, sort++, 90, 9900, null, "/images/products/rolls/mini_roll_letni.jpg", "Mini Roll літній", true));
        list.add(p("roll_lazyMangoMix", ShopProductCategory.rolls, sort++, 262, 19900, null, "/images/products/rolls/roll_lazy_mango_mix.jpg", "Рол Lazy mango mix", false));
        list.add(p("roll_alaskaShrimp", ShopProductCategory.rolls, sort++, 266, 21900, null, "/images/products/rolls/roll_alaska_s_krevetou.jpg", "Рол Alaska з креветкою", false));
        list.add(p("roll_philadelphiaClassic", ShopProductCategory.rolls, sort++, 246, 20900, null, "/images/products/rolls/roll_philadelphia_classic.jpg", "Рол Philadelphia classic", false));
        list.add(p("roll_philadelphiaTuna", ShopProductCategory.rolls, sort++, 275, 21900, null, "/images/products/rolls/roll_philadelphia_s_tunakem.jpg", "Рол Philadelphia з тунцем", false));
        list.add(p("roll_pecenaSopkaTuna", ShopProductCategory.rolls, sort++, 280, 24900, null, "/images/products/rolls/roll_pecena_sopka_s_tunakem.jpg", "Ролка Pečená sopka з тунцем", false));
        list.add(p("roll_philaSurimi", ShopProductCategory.rolls, sort++, 251, 22900, null, "/images/products/rolls/roll_od_phila_surimy.jpg", "Рол od Phila Surimy", false));
        list.add(p("roll_californiaMasago", ShopProductCategory.rolls, sort++, 236, 14900, null, "/images/products/rolls/california_roll_v_masagu.jpg", "California Roll у masago", false));
        list.add(p("roll_lazyLosos", ShopProductCategory.rolls, sort++, 286, 17900, null, "/images/products/rolls/roll_lazy_losos.jpg", "Рол Lazy Losos", false));
        list.add(p("roll_philadelphiaSesame", ShopProductCategory.rolls, sort++, 236, 12900, null, "/images/products/rolls/roll_philadelphia_v_sezamu.jpg", "Рол Philadelphia у кунжуті", false));
        list.add(p("roll_lazyTeriyaki", ShopProductCategory.rolls, sort++, 256, 17900, null, "/images/products/rolls/roll_lazy_teriyaki.jpg", "Рол Lazy Teriyaki", false));
        list.add(p("roll_philadelphiaLux", ShopProductCategory.rolls, sort++, 282, 32900, null, "/images/products/rolls/roll_philadelphia_lux.jpg", "Рол Philadelphia Lux", false));
        list.add(p("roll_vulkanWhite", ShopProductCategory.rolls, sort++, 266, 17900, null, "/images/products/rolls/roll_vulkan_white.jpg", "Рол Vulkan White", false));
        list.add(p("roll_vulkanLosos", ShopProductCategory.rolls, sort++, 260, 19900, null, "/images/products/rolls/roll_vulkan_losos.jpg", "Рол Vulkan losos", false));
        list.add(p("roll_dvaSyry", ShopProductCategory.rolls, sort++, 274, 15900, null, "/images/products/rolls/roll_dva_syry.jpg", "Рол Два сири", false));
        list.add(p("roll_kremovaRoladaTeriyaki", ShopProductCategory.rolls, sort++, 241, 13900, null, "/images/products/rolls/roll_kremova_rolada_teriyaki.jpg", "Рол Krémová roláda Teriyaki", false));
        list.add(p("roll_californiaTempura", ShopProductCategory.rolls, sort++, 235, 14900, null, "/images/products/rolls/california_roll_v_tempure.jpg", "California Roll у tempuře", false));
        list.add(p("roll_firemniTempura", ShopProductCategory.rolls, sort++, 254, 17900, null, "/images/products/rolls/roll_firemni_v_tempure.jpg", "Рол Firemní у tempuře", false));
        list.add(p("roll_bossTempura", ShopProductCategory.rolls, sort++, 240, 26900, null, "/images/products/rolls/roll_boss_v_tempure.jpg", "Рол Boss у tempuře", false));
        list.add(p("roll_miniAvocado", ShopProductCategory.rolls, sort++, 90, 6900, 9900L, "/images/products/rolls/mini_roll_s_avokadem.jpg", "Mini Roll з авокадо", false));
        list.add(p("roll_miniCheese", ShopProductCategory.rolls, sort++, 90, 7900, 9900L, "/images/products/rolls/mini_roll_se_syrem.jpg", "Mini Roll з сиром", false));
        list.add(p("roll_miniEel", ShopProductCategory.rolls, sort++, 100, 14900, null, "/images/products/rolls/mini_roll_s_uhorem.jpg", "Mini Roll з вугрем", false));
        list.add(p("roll_miniSalmon", ShopProductCategory.rolls, sort++, 90, 9900, 12900L, "/images/products/rolls/mini_roll_s_lososem.jpg", "Mini Roll з лососем", false));
        list.add(p("roll_miniCucumber", ShopProductCategory.rolls, sort++, 90, 4900, 8900L, "/images/products/rolls/mini_roll_s_okurkou.jpg", "Mini Roll з огірком", false));
        list.add(p("roll_miniTuna", ShopProductCategory.rolls, sort++, 90, 8900, 11500L, "/images/products/rolls/mini_roll_s_tunakem.jpg", "Mini Roll з тунцем", false));
        list.add(p("roll_miniTeriyaki", ShopProductCategory.rolls, sort++, 90, 8900, null, "/images/products/rolls/mini_roll_s_teriyaki.jpg", "Mini Roll з teriyaki", false));

        list.add(p("fishDog_kureciCrunch", ShopProductCategory.fishDogs, sort++, 385, 19900, null, "/images/products/fishDogs/fish_dog_kureci_crunch.jpg", "Fish-Dog Kuřecí Crunch", true));
        list.add(p("fishDog_fishDogSet", ShopProductCategory.fishDogs, sort++, 1174, 79900, null, "/images/products/fishDogs/set_fish_dog.jpg", "Сет Fish-dog"));
        list.add(p("fishDog_miniFishDogSet", ShopProductCategory.fishDogs, sort++,586, 37900, null, "/images/products/fishDogs/set_mini_fish_dog.jpg", "Сет Mini Fish-dog"));
        list.add(p("fishDog_tuna", ShopProductCategory.fishDogs, sort++, 391, 27900, null, "/images/products/fishDogs/fish_dog_s_tunakem.jpg", "Fish Dog з тунцем"));
        list.add(p("fishDog_shrimp", ShopProductCategory.fishDogs, sort++, 391, 33900, null, "/images/products/fishDogs/fish_dog_s_krevetou.jpg", "Fish-dog з креветкою"));
        list.add(p("fishDog_salmon", ShopProductCategory.fishDogs, sort++, 391, 29900, null, "/images/products/fishDogs/fish_dog_s_lososem.jpg", "Fish-dog з лососем"));
        list.add(p("fishDog_miniShrimp", ShopProductCategory.fishDogs, sort++, 195, 14900, null, "/images/products/fishDogs/fish_dog_mini_s_krevetou.jpg", "Mini fish-dog з креветкою"));
        list.add(p("fishDog_miniSalmon", ShopProductCategory.fishDogs, sort++, 195, 14900, null, "/images/products/fishDogs/fish_dog_mini_s_lososem.jpg", "Mini fish-dog з лососем"));
        list.add(p("fishDog_miniTuna", ShopProductCategory.fishDogs, sort++, 195, 13900, null, "/images/products/fishDogs/fish_dog_mini_s_tunakem.jpg", "Mini fish-dog з тунцем"));

        list.add(p("sushi_tuna", ShopProductCategory.sushi, sort++, 35, 5900, null, "/images/products/sushi/sushi_s_tunakem.jpg", "Нігірі з тунцем"));
        list.add(p("sushi_salmon", ShopProductCategory.sushi, sort++, 35, 6900, null, "/images/products/sushi/sushi_s_lososem.jpg", "Нігірі з лососем"));
        list.add(p("sushi_tigerShrimp", ShopProductCategory.sushi, sort++, 35, 6900, null, "/images/products/sushi/sushi_s_tygri_krevetou.png", "Нігірі з тигровою креветкою"));
        list.add(p("sushi_eel", ShopProductCategory.sushi, sort++, 40, 8900, null, "/images/products/sushi/sushi_s_uhorem.png", "Нігірі з вугрем"));

        list.add(p("burger_uzeneKure", ShopProductCategory.burgers, sort++,320, 24900, null, "/images/products/burgers/sushi_burger_uzene_kure.jpg", "Суші-бургер з копченою куркою"));
        list.add(p("burger_salmon", ShopProductCategory.burgers, sort++,310, 33900, null, "/images/products/burgers/sushi_burger_s_lososem.jpg", "Суші-бургер з лососем"));
        list.add(p("burger_shrimp", ShopProductCategory.burgers, sort++,298, 34900, null, "/images/products/burgers/sushi_burger_s_krevetami.jpg", "Суші-бургер з креветками"));

        list.addAll(buildDrinks(SORT_FIRST_DRINK));
        return list;
    }

    private static List<ShopProduct> buildDrinks(int startSortOrder) {
        List<ShopProduct> drinks = new ArrayList<>();
        int s = startSortOrder;
        drinks.add(
                drink(
                        "drink_cocaCola033",
                        s++,
                        330,
                        4900,
                        "/images/products/drinks/coca-cola-0_33l.png",
                        "Напій Coca-Cola 0,33 л",
                        "Nápoj Coca-Cola 0,33 l",
                        "Coca-Cola 0.33 l"));
        drinks.add(
                drink(
                        "drink_cocaCola05",
                        s++,
                        500,
                        5900,
                        "/images/products/drinks/coca-cola-0_5l.png",
                        "Напій Coca-Cola 0,5 л",
                        "Nápoj Coca-Cola 0,5 l",
                        "Coca-Cola 0.5 l"));
        drinks.add(
                drink(
                        "drink_cocaColaZero033",
                        s++,
                        330,
                        4900,
                        "/images/products/drinks/coca-cola-zero-0_33l.png",
                        "Напій Coca-Cola Zero 0,33 л",
                        "Nápoj Coca-Cola Zero 0,33 l",
                        "Coca-Cola Zero 0.33 l"));
        drinks.add(
                drink(
                        "drink_cocaColaZero05",
                        s++,
                        500,
                        5900,
                        "/images/products/drinks/coca-cola-zero-0_5l.png",
                        "Напій Coca-Cola Zero 0,5 л",
                        "Nápoj Coca-Cola Zero 0,5 l",
                        "Coca-Cola Zero 0.5 l"));
        drinks.add(
                drink(
                        "drink_fanta033",
                        s++,
                        330,
                        4900,
                        "/images/products/drinks/fanta-0_33l.png",
                        "Напій Fanta 0,33 л",
                        "Nápoj Fanta 0,33 l",
                        "Fanta 0.33 l"));
        drinks.add(
                drink(
                        "drink_fanta05",
                        s++,
                        500,
                        5900,
                        "/images/products/drinks/fanta-0_5l.png",
                        "Напій Fanta 0,5 л",
                        "Nápoj Fanta 0,5 l",
                        "Fanta 0.5 l"));
        drinks.add(
                drink(
                        "drink_sprite033",
                        s++,
                        330,
                        4900,
                        "/images/products/drinks/sprite-0_33l.png",
                        "Напій Sprite 0,33 л",
                        "Nápoj Sprite 0,33 l",
                        "Sprite 0.33 l"));
        drinks.add(
                drink(
                        "drink_sprite05",
                        s++,
                        500,
                        5900,
                        "/images/products/drinks/sprite-0_5l.png",
                        "Напій Sprite 0,5 л",
                        "Nápoj Sprite 0,5 l",
                        "Sprite 0.5 l"));
        return drinks;
    }

    private static ShopProduct p(
            String id,
            ShopProductCategory category,
            int sortOrder,
            Integer weightGrams,
            long priceCents,
            Long compareAtCents,
            String imagePath,
            String ukName) {
        return p(id, category, sortOrder, weightGrams, priceCents, compareAtCents, imagePath, ukName, false);
    }

    private static ShopProduct p(
            String id,
            ShopProductCategory category,
            int sortOrder,
            Integer weightGrams,
            long priceCents,
            Long compareAtCents,
            String imagePath,
            String ukName,
            boolean newProduct) {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("uk", ukName);
        return new ShopProduct()
                .setId(id)
                .setCategory(category)
                .setAllCities(true)
                .setNames(names)
                .setWeightGrams(weightGrams)
                .setPriceCents(priceCents)
                .setCompareAtCents(compareAtCents)
                .setImagePath(imagePath)
                .setActive(true)
                .setNewProduct(newProduct)
                .setSortOrder(sortOrder);
    }

    private static ShopProduct drink(
            String id,
            int sortOrder,
            int weightGrams,
            long priceCents,
            String imagePath,
            String nameUk,
            String nameCs,
            String nameEn) {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("uk", nameUk);
        names.put("cs", nameCs);
        names.put("en", nameEn);
        return new ShopProduct()
                .setId(id)
                .setCategory(ShopProductCategory.drinks)
                .setAllCities(true)
                .setNames(names)
                .setWeightGrams(weightGrams)
                .setPriceCents(priceCents)
                .setCompareAtCents(null)
                .setImagePath(imagePath)
                .setActive(true)
                .setSortOrder(sortOrder);
    }

}
