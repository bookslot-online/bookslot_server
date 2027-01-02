package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductCategory;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;
import com.panasiuk.pidkati.model.shop.ShopProductSetContent;
import com.panasiuk.pidkati.service.shop.ShopCatalogCopyService;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class ShopProductDTO {

    private String id;
    private ShopProductCategory category;
    private boolean allCities;
    private List<String> cityIds;
    private Map<String, String> names;
    private Map<String, String> descriptions;
    private Map<String, String> ingredients;
    private ShopProductSetContent setContent;
    private List<String> allowedExtraOptionProductIds;
    private Integer weightGrams;
    private long priceCents;
    private Long compareAtCents;
    private String imagePath;
    private String iikoProductId;
    private boolean active;
    private boolean newProduct;
    private int sortOrder;
    private List<ShopProductFilterCategory> filterCategories;
    private String fullText;
    /** Average star rating from active reviews; null when there are no reviews. */
    private Double averageRating;
    private int reviewCount;

    public static ShopProductDTO fromEntity(ShopProduct p) {
        return fromEntity(p, null, 0, null);
    }

    public static ShopProductDTO fromEntity(ShopProduct p, ShopCatalogCopyService copy) {
        return fromEntity(p, null, 0, copy);
    }

    public static ShopProductDTO fromEntity(ShopProduct p, Double averageRating, int reviewCount) {
        return fromEntity(p, averageRating, reviewCount, null);
    }

    public static ShopProductDTO fromEntity(
            ShopProduct p, Double averageRating, int reviewCount, ShopCatalogCopyService copy) {
        ShopProductSetContent setContent = p.getSetContent();
        if (copy != null) {
            setContent = copy.enrich(setContent);
        }
        return new ShopProductDTO()
                .setId(p.getId())
                .setCategory(p.getCategory())
                .setAllCities(p.isAllCities())
                .setCityIds(p.getCityIds())
                .setNames(p.getNames() != null ? new LinkedHashMap<>(p.getNames()) : new LinkedHashMap<>())
                .setDescriptions(p.getDescriptions() != null ? new LinkedHashMap<>(p.getDescriptions()) : new LinkedHashMap<>())
                .setIngredients(p.getIngredients() != null ? new LinkedHashMap<>(p.getIngredients()) : new LinkedHashMap<>())
                .setSetContent(setContent)
                .setAllowedExtraOptionProductIds(p.getAllowedExtraOptionProductIds() != null ? List.copyOf(p.getAllowedExtraOptionProductIds()) : List.of())
                .setWeightGrams(p.getWeightGrams())
                .setPriceCents(p.getPriceCents())
                .setCompareAtCents(p.getCompareAtCents())
                .setImagePath(p.getImagePath())
                .setIikoProductId(p.getIikoProductId())
                .setActive(p.isActive())
                .setNewProduct(p.isNewProduct())
                .setSortOrder(p.getSortOrder())
                .setFilterCategories(
                        p.getFilterCategories() != null ? List.copyOf(p.getFilterCategories()) : List.of())
                .setFullText(p.getFullText())
                .setAverageRating(averageRating)
                .setReviewCount(reviewCount);
    }

    public ShopProduct toEntity() {
        return toEntity(null);
    }

    public ShopProduct toEntity(ShopCatalogCopyService copy) {
        ShopProductSetContent persisted = setContent;
        if (copy != null) {
            persisted = copy.stripReadModel(setContent);
        } else if (persisted != null && persisted.getItems() != null) {
            persisted.getItems().forEach(item -> item.setNames(null));
        }
        return new ShopProduct()
                .setId(id)
                .setCategory(category)
                .setAllCities(allCities)
                .setCityIds(cityIds != null ? cityIds : List.of())
                .setNames(names != null ? names : new LinkedHashMap<>())
                .setDescriptions(descriptions != null ? descriptions : new LinkedHashMap<>())
                .setIngredients(ingredients != null ? ingredients : new LinkedHashMap<>())
                .setSetContent(persisted)
                .setAllowedExtraOptionProductIds(allowedExtraOptionProductIds != null ? allowedExtraOptionProductIds : List.of())
                .setWeightGrams(weightGrams)
                .setPriceCents(priceCents)
                .setCompareAtCents(compareAtCents)
                .setImagePath(imagePath)
                .setIikoProductId(iikoProductId)
                .setActive(active)
                .setNewProduct(newProduct)
                .setSortOrder(sortOrder)
                .setFilterCategories(filterCategories != null ? filterCategories : List.of())
                .setFullText(fullText != null ? fullText : "");
    }
}
