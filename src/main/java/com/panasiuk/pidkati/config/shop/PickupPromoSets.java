package com.panasiuk.pidkati.config.shop;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Legacy {@code /zaberi-sam-so-skidkoj-c89/} — pickup-only promotional set pricing. */
@Slf4j
final class PickupPromoSets {

    private static final String RESOURCE = "pickup-promo-sets.json";

    private static final Set<String> CATALOG_PRODUCT_IDS = new HashSet<>();
    private static final List<String> DISPLAY_ORDER = load();

    private PickupPromoSets() {}

    static boolean isPickupPromo(String productId) {
        return productId != null && CATALOG_PRODUCT_IDS.contains(productId);
    }

    static List<String> displayOrder() {
        return DISPLAY_ORDER;
    }

    private static List<String> load() {
        try (InputStream in = PickupPromoSets.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                log.warn("Missing {} — pickup promo catalog will be empty", RESOURCE);
                return List.of();
            }
            ObjectMapper mapper = new ObjectMapper();
            Map<String, Object> root = mapper.readValue(in, new TypeReference<>() {});
            Object catalog = root.get("catalogProductIds");
            if (catalog instanceof List<?> list) {
                for (Object id : list) {
                    if (id instanceof String s) {
                        CATALOG_PRODUCT_IDS.add(s);
                    }
                }
            }
            Object order = root.get("displayOrder");
            if (order instanceof List<?> list) {
                List<String> ids = new ArrayList<>();
                for (Object id : list) {
                    if (id instanceof String s && CATALOG_PRODUCT_IDS.contains(s)) {
                        ids.add(s);
                    }
                }
                for (String id : CATALOG_PRODUCT_IDS) {
                    if (!ids.contains(id)) {
                        ids.add(id);
                    }
                }
                return List.copyOf(ids);
            }
            return List.copyOf(CATALOG_PRODUCT_IDS);
        } catch (Exception e) {
            log.warn("Could not read {}: {}", RESOURCE, e.getMessage());
            return List.of();
        }
    }
}
