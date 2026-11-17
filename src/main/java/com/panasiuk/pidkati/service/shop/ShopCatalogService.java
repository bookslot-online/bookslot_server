package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.ShopProductDTO;
import com.panasiuk.pidkati.model.shop.ShopCatalogSort;
import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductCategory;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;
import com.panasiuk.pidkati.repository.shop.ShopProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ShopCatalogService {

    private final ShopProductRepository shopProductRepository;
    private final ShopProductReviewStatsLookup reviewStatsLookup;
    private final ShopCatalogCopyService shopCatalogCopyService;

    /** Product-page add-on SKUs ({@code extra_wasabi1}, roll toppings, …) use sortOrder ≥ this; hidden from /shop/extras. */
    private static final int EXTRAS_PRODUCT_OPTION_SORT_BASE = 1000;

    public List<ShopProductDTO> listCatalog(String cityId, ShopProductCategory category) {
        return listCatalog(cityId, category, null, null, ShopCatalogSort.featured);
    }

    public List<ShopProductDTO> listCatalog(
            String cityId,
            ShopProductCategory category,
            ShopProductFilterCategory filterCategory) {
        return listCatalog(cityId, category, filterCategory, null, ShopCatalogSort.featured);
    }

    public List<ShopProductDTO> listCatalog(
            String cityId,
            ShopProductCategory category,
            ShopProductFilterCategory filterCategory,
            String searchQuery,
            ShopCatalogSort sort) {
        List<String> cityAliases = ShopCityAliases.aliasesForQuery(cityId);
        List<ShopProduct> list = filterCategory == null
                ? shopProductRepository.findActiveByCityAndCategory(cityAliases, category)
                : shopProductRepository.findActiveByCityCategoryAndFilter(cityAliases, category, filterCategory);
        if (category == ShopProductCategory.extras) {
            list = list.stream()
                    .filter(p -> p.getSortOrder() < EXTRAS_PRODUCT_OPTION_SORT_BASE)
                    .toList();
        }

        List<String> searchTokens = ShopCatalogSearch.tokenize(searchQuery);
        list = list.stream().filter(p -> ShopCatalogSearch.matches(p, searchTokens)).toList();

        ShopCatalogSort effectiveSort = sort != null ? sort : ShopCatalogSort.featured;
        Map<String, ShopProductReviewStatsLookup.ProductReviewStats> reviewStats =
                effectiveSort == ShopCatalogSort.rating_desc
                        ? reviewStatsLookup.statsForProducts(list.stream().map(ShopProduct::getId).toList())
                        : Map.of();

        list = new ArrayList<>(list);
        list.sort(catalogComparator(effectiveSort, reviewStats));

        Map<String, ShopProductReviewStatsLookup.ProductReviewStats> statsForDto =
                reviewStats.isEmpty()
                        ? reviewStatsLookup.statsForProducts(list.stream().map(ShopProduct::getId).toList())
                        : reviewStats;

        return list.stream()
                .map(p -> toDtoWithStats(p, statsForDto.get(p.getId())))
                .toList();
    }

    public Optional<ShopProductDTO> findActiveInCity(String productId, String cityId) {
        return shopProductRepository.findById(productId)
                .filter(ShopProduct::isActive)
                .filter(p -> p.isAllCities()
                        || (p.getCityIds() != null
                                && p.getCityIds().stream().anyMatch(pc -> ShopCityAliases.sameCity(pc, cityId))))
                .map(p -> {
                    Map<String, ShopProductReviewStatsLookup.ProductReviewStats> stats =
                            reviewStatsLookup.statsForProducts(List.of(productId));
                    return toDtoWithStats(p, stats.get(productId));
                });
    }

    public List<ShopProductDTO> listAllowedExtrasForProduct(String baseProductId, String cityId) {
        ShopProduct base = shopProductRepository.findById(baseProductId)
                .filter(ShopProduct::isActive)
                .orElseThrow(() -> new IllegalArgumentException("Base product not found or inactive"));
        if (!base.isAllCities()
                && (base.getCityIds() == null || base.getCityIds().stream().noneMatch(pc -> ShopCityAliases.sameCity(pc, cityId)))) {
            throw new IllegalArgumentException("Base product is not available in this city");
        }

        List<String> rawRules = base.getAllowedExtraOptionProductIds() != null
                ? base.getAllowedExtraOptionProductIds()
                : List.of();
        if (rawRules.isEmpty()) {
            return List.of();
        }

        List<ShopProduct> extras = shopProductRepository.findActiveByCityAndCategory(
                ShopCityAliases.aliasesForQuery(cityId), ShopProductCategory.extras);
        boolean allowAll = rawRules.stream().anyMatch("*"::equals);
        Set<String> includeIds = new HashSet<>();
        Set<String> excludeIds = new HashSet<>();
        for (String rule : rawRules) {
            if (rule == null || rule.isBlank()) continue;
            String trimmed = rule.trim();
            if ("*".equals(trimmed)) continue;
            if (trimmed.startsWith("-") && trimmed.length() > 1) {
                excludeIds.add(trimmed.substring(1));
                continue;
            }
            includeIds.add(trimmed);
        }

        return extras.stream()
                .filter(p -> p.getSortOrder() >= EXTRAS_PRODUCT_OPTION_SORT_BASE)
                .filter(p -> allowAll || includeIds.contains(p.getId()))
                .filter(p -> !excludeIds.contains(p.getId()))
                .sorted(Comparator.comparingInt(ShopProduct::getSortOrder))
                .map(p -> ShopProductDTO.fromEntity(p, shopCatalogCopyService))
                .toList();
    }

    private ShopProductDTO toDtoWithStats(
            ShopProduct product, ShopProductReviewStatsLookup.ProductReviewStats stats) {
        if (stats == null || stats.reviewCount() <= 0) {
            return ShopProductDTO.fromEntity(product, shopCatalogCopyService);
        }
        return ShopProductDTO.fromEntity(product, stats.averageRating(), stats.reviewCount(), shopCatalogCopyService);
    }

    private static Comparator<ShopProduct> catalogComparator(
            ShopCatalogSort sort, Map<String, ShopProductReviewStatsLookup.ProductReviewStats> reviewStats) {
        return switch (sort) {
            case price_asc -> Comparator.comparingLong(ShopProduct::getPriceCents).thenComparingInt(ShopProduct::getSortOrder);
            case price_desc ->
                    Comparator.comparingLong(ShopProduct::getPriceCents).reversed().thenComparingInt(ShopProduct::getSortOrder);
            case rating_desc -> Comparator
                    .comparingDouble((ShopProduct p) -> reviewStats.getOrDefault(p.getId(), new ShopProductReviewStatsLookup.ProductReviewStats(0, 0))
                            .averageRating())
                    .reversed()
                    .thenComparingInt(ShopProduct::getSortOrder);
            case featured -> catalogDisplayOrder();
        };
    }

    /** Novinka first within category, then legacy sortOrder. */
    private static Comparator<ShopProduct> catalogDisplayOrder() {
        return Comparator
                .comparingInt((ShopProduct p) -> p.isNewProduct() ? 0 : 1)
                .thenComparingInt(ShopProduct::getSortOrder);
    }
}
