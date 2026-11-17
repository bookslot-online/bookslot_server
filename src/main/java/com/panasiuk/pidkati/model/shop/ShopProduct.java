package com.panasiuk.pidkati.model.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "shop_products")
public class ShopProduct {

    @Id
    @NotBlank
    private String id;

    @NotNull
    private ShopProductCategory category;

    /** When true, {@link #cityIds} is ignored for catalog filtering. */
    private boolean allCities = true;

    private List<String> cityIds = new ArrayList<>();

    /**
     * Locale code → localized name (e.g. uk, cs, en). Name keys in UI still map via {@link #id}.
     */
    private Map<String, String> names = new LinkedHashMap<>();

    private Map<String, String> descriptions = new LinkedHashMap<>();
    private Map<String, String> ingredients = new LinkedHashMap<>();

    /**
     * Locale-independent set composition (SKU refs / catalog keys + side quantities).
     */
    private ShopProductSetContent setContent;
    /**
     * Optional allow-list of extra product ids that can be attached to this base product.
     * Empty list means "no add-ons for this product".
     */
    private List<String> allowedExtraOptionProductIds = new ArrayList<>();

    private Integer weightGrams;
    /** Price in minor currency units (haléř for CZK). */
    private long priceCents;
    private Long compareAtCents;

    private String imagePath;
    /** iiko menu product UUID used when exporting orders to iikoCloud. */
    private String iikoProductId;

    private boolean active = true;
    /** When true, storefront shows a “new product” badge on the product image. */
    private boolean newProduct = false;
    private int sortOrder;

    /** Quick-filter tags for sets/rolls subcategory chips (e.g. sets_1_kg, rolls_philadelphia). */
    private List<ShopProductFilterCategory> filterCategories = new ArrayList<>();

    /** Lowercased search blob built from names, descriptions, ingredients and filter tags. */
    private String fullText = "";
}
