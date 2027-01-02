package com.panasiuk.pidkati.model.shop;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Transient;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
public class ShopSetCompositionItem {

    /** Sellable catalog SKU when the line maps 1:1 to a product. */
    private String productId;

    /** Closed vocabulary key for marketing-only lines that are not SKUs. */
    private String catalogKey;

    /** Piece count shown next to the name; null when the line has no quantity. */
    private Integer quantity;

    private boolean gift;

    /** Read-model labels joined at DTO mapping time — never persisted. */
    @Transient
    private Map<String, String> names = new LinkedHashMap<>();
}
