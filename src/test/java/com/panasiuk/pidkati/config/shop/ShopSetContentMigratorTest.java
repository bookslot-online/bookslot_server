package com.panasiuk.pidkati.config.shop;

import com.panasiuk.pidkati.model.shop.ShopProductSetContent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopSetContentMigratorTest {

    @Test
    void toEntity_mapsItemsSidesAndGift() {
        ShopSetContentMigrator.MappedItem gift = new ShopSetContentMigrator.MappedItem();
        gift.productId = "roll_lazyLosos";
        gift.gift = true;
        ShopSetContentMigrator.MappedItem key = new ShopSetContentMigrator.MappedItem();
        key.catalogKey = "lazyTuna";
        key.quantity = 4;
        ShopSetContentMigrator.MappedSides sides = new ShopSetContentMigrator.MappedSides();
        sides.soy = 2;
        sides.ginger = 2;
        sides.wasabi = 2;
        ShopSetContentMigrator.MappedSet mapped = new ShopSetContentMigrator.MappedSet();
        mapped.items = List.of(gift, key);
        mapped.chopsticksCount = 5;
        mapped.pieceCount = 40;
        mapped.sides = sides;

        ShopProductSetContent entity = ShopSetContentMigrator.toEntity(mapped);
        assertTrue(entity.hasItems());
        assertEquals("roll_lazyLosos", entity.getItems().get(0).getProductId());
        assertTrue(entity.getItems().get(0).isGift());
        assertEquals("lazyTuna", entity.getItems().get(1).getCatalogKey());
        assertEquals(4, entity.getItems().get(1).getQuantity());
        assertEquals(5, entity.getChopsticksCount());
        assertEquals(40, entity.getPieceCount());
        assertEquals(2, entity.getSides().getSoy());
    }
}
