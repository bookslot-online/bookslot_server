package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopProduct;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Token matching against {@link ShopProduct#getFullText()}. */
public final class ShopCatalogSearch {

    private ShopCatalogSearch() {}

    public static List<String> tokenize(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return Arrays.stream(query.toLowerCase(Locale.ROOT).trim().split("\\s+"))
                .filter(token -> !token.isBlank())
                .toList();
    }

    public static boolean matches(ShopProduct product, List<String> tokens) {
        if (tokens.isEmpty()) {
            return true;
        }
        String haystack = product.getFullText();
        if (haystack == null || haystack.isBlank()) {
            return false;
        }
        String normalized = haystack.toLowerCase(Locale.ROOT);
        return tokens.stream().allMatch(normalized::contains);
    }
}
