package com.panasiuk.pidkati.config.shop;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductSetContent;
import com.panasiuk.pidkati.model.shop.ShopSetCompositionItem;
import com.panasiuk.pidkati.model.shop.ShopSetSidesQuantities;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Writes locale-independent {@code setContent} from {@code set-content-map.json} and drops legacy
 * {@code setContentByLocale}. Fails loud if Mongo still has unmapped Czech composition.
 */
@Component
@Profile("!test")
@DependsOn("shopCatalogSeedRunner")
@Order(Ordered.LOWEST_PRECEDENCE)
@RequiredArgsConstructor
@Slf4j
public class ShopSetContentMigrator implements ApplicationRunner {

    private static final String MAP_RESOURCE = "set-content-map.json";
    private static final String COLLECTION = "shop_products";

    private final MongoTemplate mongoTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void run(ApplicationArguments args) {
        try {
            Map<String, MappedSet> map = loadMap();
            failIfUnmappedLegacy(map.keySet());
            int applied = 0;
            int skipped = 0;
            for (Map.Entry<String, MappedSet> entry : map.entrySet()) {
                ShopProduct product = mongoTemplate.findById(entry.getKey(), ShopProduct.class);
                if (product == null) {
                    log.warn("set-content-map: product {} not in Mongo, skip", entry.getKey());
                    continue;
                }
                if (product.getSetContent() != null && product.getSetContent().hasItems()) {
                    skipped++;
                    continue;
                }
                mongoTemplate.updateFirst(
                        Query.query(Criteria.where("_id").is(entry.getKey())),
                        new Update().set("setContent", toEntity(entry.getValue())),
                        ShopProduct.class);
                applied++;
            }
            var unset = mongoTemplate.updateMulti(
                    Query.query(Criteria.where("setContentByLocale").exists(true)),
                    new Update().unset("setContentByLocale"),
                    ShopProduct.class);
            log.info(
                    "Set content migration: applied={}, skippedAlreadyStructured={}, unsetLegacy={}",
                    applied,
                    skipped,
                    unset.getModifiedCount());
        } catch (DataAccessResourceFailureException e) {
            log.warn("Set content migration skipped — MongoDB unavailable: {}", e.getMessage());
        }
    }

    private void failIfUnmappedLegacy(Set<String> mappedIds) {
        Query leftover = Query.query(
                Criteria.where("setContentByLocale.cs.compositionLines.0").exists(true)
                        .and("_id").nin(mappedIds));
        leftover.fields().include("_id");
        List<Document> docs = mongoTemplate.find(leftover, Document.class, COLLECTION);
        if (docs.isEmpty()) {
            return;
        }
        String ids = docs.stream().map(d -> String.valueOf(d.get("_id"))).collect(Collectors.joining(", "));
        throw new IllegalStateException(
                "Unmapped setContentByLocale.cs composition for products: " + ids
                        + ". Add them to " + MAP_RESOURCE);
    }

    private Map<String, MappedSet> loadMap() {
        ClassPathResource resource = new ClassPathResource(MAP_RESOURCE);
        if (!resource.exists()) {
            throw new IllegalStateException(MAP_RESOURCE + " is missing on the classpath");
        }
        try (InputStream is = resource.getInputStream()) {
            return objectMapper.readValue(is, new TypeReference<LinkedHashMap<String, MappedSet>>() {});
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read " + MAP_RESOURCE, e);
        }
    }

    static ShopProductSetContent toEntity(MappedSet mapped) {
        ShopProductSetContent content = new ShopProductSetContent();
        List<ShopSetCompositionItem> items = new ArrayList<>();
        if (mapped.items != null) {
            for (MappedItem item : mapped.items) {
                items.add(new ShopSetCompositionItem()
                        .setProductId(blankToNull(item.productId))
                        .setCatalogKey(blankToNull(item.catalogKey))
                        .setQuantity(item.quantity)
                        .setGift(item.gift));
            }
        }
        content.setItems(items);
        content.setChopsticksCount(mapped.chopsticksCount);
        content.setPieceCount(mapped.pieceCount);
        if (mapped.sides != null) {
            content.setSides(new ShopSetSidesQuantities()
                    .setSoy(mapped.sides.soy)
                    .setGinger(mapped.sides.ginger)
                    .setWasabi(mapped.sides.wasabi));
        }
        return content;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public static final class MappedSet {
        public List<MappedItem> items;
        public Integer chopsticksCount;
        public MappedSides sides;
        public Integer pieceCount;
    }

    public static final class MappedItem {
        public String productId;
        public String catalogKey;
        public Integer quantity;
        public boolean gift;
    }

    public static final class MappedSides {
        public int soy;
        public int ginger;
        public int wasabi;
    }
}
