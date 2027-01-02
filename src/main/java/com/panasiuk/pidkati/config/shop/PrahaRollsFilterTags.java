package com.panasiuk.pidkati.config.shop;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;
import lombok.extern.slf4j.Slf4j;

import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Quick-filter membership for Prague legacy roll subcategories ({@code praha.sushiboss.cz/rolly/…-c18c*}).
 */
@Slf4j
final class PrahaRollsFilterTags {

    private static final String RESOURCE = "praha-rolls-filter-tags.json";

    private static final Set<String> CATALOG_PRODUCT_IDS = new HashSet<>();
    private static final Map<String, List<ShopProductFilterCategory>> FILTER_TAGS_BY_PRODUCT_ID = load();

    private PrahaRollsFilterTags() {}

    static boolean isCatalogRoll(String productId) {
        return productId != null && CATALOG_PRODUCT_IDS.contains(productId);
    }

    static List<ShopProductFilterCategory> forProductId(String productId) {
        if (productId == null || productId.isBlank()) {
            return List.of();
        }
        return FILTER_TAGS_BY_PRODUCT_ID.getOrDefault(productId, List.of());
    }

    private static Map<String, List<ShopProductFilterCategory>> load() {
        try (InputStream in = PrahaRollsFilterTags.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                log.warn("Missing {} — Prague roll filters will not apply", RESOURCE);
                return Map.of();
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
            Object tags = root.get("filterTagsByProductId");
            if (!(tags instanceof Map<?, ?> raw)) {
                return Map.of();
            }
            Map<String, List<ShopProductFilterCategory>> out = new HashMap<>();
            for (Map.Entry<?, ?> entry : raw.entrySet()) {
                if (!(entry.getKey() instanceof String productId) || !(entry.getValue() instanceof List<?> tagList)) {
                    continue;
                }
                List<ShopProductFilterCategory> parsed = tagList.stream()
                        .filter(String.class::isInstance)
                        .map(String.class::cast)
                        .map(PrahaRollsFilterTags::parseTag)
                        .filter(t -> t != null)
                        .toList();
                out.put(productId, parsed);
            }
            log.info(
                    "Loaded Prague roll filter tags for {} catalog products ({} with at least one tag)",
                    CATALOG_PRODUCT_IDS.size(),
                    out.values().stream().filter(l -> !l.isEmpty()).count());
            return Map.copyOf(out);
        } catch (Exception ex) {
            log.warn("Could not read {}: {}", RESOURCE, ex.getMessage());
            return Map.of();
        }
    }

    private static ShopProductFilterCategory parseTag(String raw) {
        try {
            return ShopProductFilterCategory.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            log.warn("Unknown Prague roll filter tag: {}", raw);
            return null;
        }
    }
}
