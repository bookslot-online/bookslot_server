package com.panasiuk.pidkati.service.shop;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.model.shop.ShopProductSetContent;
import com.panasiuk.pidkati.model.shop.ShopSetCompositionItem;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Joins locale-independent set composition to catalog copy (product names + set-item names).
 */
@Component
@Slf4j
public class ShopCatalogCopyService {

    private static final String PRODUCT_NAMES = "shop-product-names.json";
    private static final String SET_ITEM_NAMES = "shop-set-item-names.json";

    private final Map<String, Map<String, String>> productNames;
    private final Map<String, Map<String, String>> setItemNames;

    public ShopCatalogCopyService(ObjectMapper objectMapper) {
        this.productNames = loadMap(objectMapper, PRODUCT_NAMES);
        this.setItemNames = loadMap(objectMapper, SET_ITEM_NAMES);
    }

    public Map<String, String> productNames(String productId) {
        if (productId == null) {
            return Map.of();
        }
        Map<String, String> names = productNames.get(productId);
        return names != null ? new LinkedHashMap<>(names) : Map.of();
    }

    public ShopProductSetContent enrich(ShopProductSetContent stored) {
        if (stored == null || !stored.hasItems()) {
            return stored;
        }
        ShopProductSetContent copy = new ShopProductSetContent()
                .setChopsticksCount(stored.getChopsticksCount())
                .setSides(stored.getSides())
                .setPieceCount(stored.getPieceCount());
        List<ShopSetCompositionItem> items = new ArrayList<>();
        for (ShopSetCompositionItem item : stored.getItems()) {
            ShopSetCompositionItem next = new ShopSetCompositionItem()
                    .setProductId(item.getProductId())
                    .setCatalogKey(item.getCatalogKey())
                    .setQuantity(item.getQuantity())
                    .setGift(item.isGift())
                    .setNames(resolveItemNames(item));
            items.add(next);
        }
        copy.setItems(items);
        return copy;
    }

    public ShopProductSetContent stripReadModel(ShopProductSetContent incoming) {
        if (incoming == null || incoming.getItems() == null) {
            return incoming;
        }
        for (ShopSetCompositionItem item : incoming.getItems()) {
            item.setNames(null);
        }
        return incoming;
    }

    private Map<String, String> resolveItemNames(ShopSetCompositionItem item) {
        if (item.getProductId() != null && !item.getProductId().isBlank()) {
            Map<String, String> fromSku = productNames.get(item.getProductId());
            if (fromSku != null && !fromSku.isEmpty()) {
                return new LinkedHashMap<>(fromSku);
            }
        }
        if (item.getCatalogKey() != null && !item.getCatalogKey().isBlank()) {
            Map<String, String> fromKey = setItemNames.get(item.getCatalogKey());
            if (fromKey != null && !fromKey.isEmpty()) {
                return new LinkedHashMap<>(fromKey);
            }
        }
        return new LinkedHashMap<>();
    }

    private static Map<String, Map<String, String>> loadMap(ObjectMapper objectMapper, String resource) {
        ClassPathResource file = new ClassPathResource(resource);
        if (!file.exists()) {
            throw new IllegalStateException(resource + " is missing on the classpath");
        }
        try (InputStream is = file.getInputStream()) {
            return objectMapper.readValue(is, new TypeReference<LinkedHashMap<String, Map<String, String>>>() {});
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + resource, e);
        }
    }
}
