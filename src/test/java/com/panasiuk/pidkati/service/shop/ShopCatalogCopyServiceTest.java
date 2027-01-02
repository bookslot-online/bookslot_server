package com.panasiuk.pidkati.service.shop;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.model.shop.ShopProductSetContent;
import com.panasiuk.pidkati.model.shop.ShopSetCompositionItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopCatalogCopyServiceTest {

    private ShopCatalogCopyService copy;

    @BeforeEach
    void setUp() {
        copy = new ShopCatalogCopyService(new ObjectMapper());
    }

    @Test
    void enrich_joinsSkuAndCatalogKeyNames() {
        ShopSetCompositionItem sku = new ShopSetCompositionItem()
                .setProductId("roll_philadelphia")
                .setQuantity(4);
        ShopSetCompositionItem key = new ShopSetCompositionItem()
                .setCatalogKey("lazyTuna")
                .setGift(true);
        ShopProductSetContent stored = new ShopProductSetContent().setItems(java.util.List.of(sku, key));

        ShopProductSetContent dto = copy.enrich(stored);
        assertEquals("Philadelphia roll", CatalogLocales.pick(dto.getItems().get(0).getNames(), "en"));
        assertTrue(dto.getItems().get(1).isGift());
        assertEquals("Lazy tuna roll", CatalogLocales.pick(dto.getItems().get(1).getNames(), "en"));
        assertEquals("Рол Лінивий тунець", CatalogLocales.pick(dto.getItems().get(1).getNames(), "uk"));
    }

    @Test
    void stripReadModel_clearsJoinedNames() {
        ShopSetCompositionItem item = new ShopSetCompositionItem()
                .setCatalogKey("lazyTuna")
                .setNames(java.util.Map.of("en", "x"));
        ShopProductSetContent content = new ShopProductSetContent().setItems(java.util.List.of(item));
        copy.stripReadModel(content);
        assertTrue(item.getNames() == null || item.getNames().isEmpty());
    }
}
