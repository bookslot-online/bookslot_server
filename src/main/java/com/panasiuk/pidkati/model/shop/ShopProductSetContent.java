package com.panasiuk.pidkati.model.shop;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
public class ShopProductSetContent {

    /** Locale-independent composition: SKU refs and/or catalog keys. */
    private List<ShopSetCompositionItem> items = new ArrayList<>();

    private Integer chopsticksCount;
    private ShopSetSidesQuantities sides;
    private Integer pieceCount;

    public boolean hasItems() {
        return items != null && !items.isEmpty();
    }
}
