package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;

import java.util.Locale;
import java.util.Map;

/** Builds a normalized full-text blob for keyword search over catalog products. */
public final class ShopProductFullTextBuilder {

    private ShopProductFullTextBuilder() {}

    public static String build(ShopProduct product) {
        if (product == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (product.getId() != null && !product.getId().isBlank()) {
            sb.append(product.getId()).append(' ');
            sb.append(product.getId().replace('_', ' ')).append(' ');
        }
        appendMap(sb, product.getNames());
        appendMap(sb, product.getDescriptions());
        appendMap(sb, product.getIngredients());
        if (product.getFilterCategories() != null) {
            for (ShopProductFilterCategory category : product.getFilterCategories()) {
                sb.append(category.name().replace('_', ' ')).append(' ');
            }
        }
        return normalize(sb.toString());
    }

    private static void appendMap(StringBuilder sb, Map<String, String> map) {
        if (map == null || map.isEmpty()) {
            return;
        }
        for (String value : map.values()) {
            if (value != null && !value.isBlank()) {
                sb.append(value).append(' ');
            }
        }
    }

    private static String normalize(String raw) {
        return raw.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
