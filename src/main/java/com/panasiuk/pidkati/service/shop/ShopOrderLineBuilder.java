package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.CreateShopOrderLineDTO;
import com.panasiuk.pidkati.dto.shop.CreateShopOrderSelectedOptionDTO;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopOrderLineItem;
import com.panasiuk.pidkati.model.shop.ShopOrderSelectedOptionSnapshot;
import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductCategory;
import com.panasiuk.pidkati.repository.shop.ShopProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates requested order lines against the active product catalog, prices them, and produces
 * immutable line-item snapshots plus the computed subtotal.
 *
 * <p>Single responsibility: pricing &amp; snapshotting. Neither persistence nor payment concerns live here.</p>
 */
@Component
@RequiredArgsConstructor
public class ShopOrderLineBuilder {

    private final ShopProductRepository shopProductRepository;

    public record BuiltLines(
            List<ShopOrderLineItem> items,
            long subtotalCents,
            Map<String, ShopProduct> allProductsById) {
    }

    public BuiltLines build(String cityId, List<CreateShopOrderLineDTO> requestedLines) {
        return build(cityId, requestedLines, null, ShopFulfillmentChannel.DELIVERY);
    }

    public BuiltLines build(String cityId, List<CreateShopOrderLineDTO> requestedLines, String locale) {
        return build(cityId, requestedLines, locale, ShopFulfillmentChannel.DELIVERY);
    }

    public BuiltLines build(
            String cityId,
            List<CreateShopOrderLineDTO> requestedLines,
            String locale,
            ShopFulfillmentChannel fulfillmentChannel) {
        Set<String> baseProductIds = new LinkedHashSet<>();
        Set<String> optionProductIds = new LinkedHashSet<>();
        for (CreateShopOrderLineDTO line : requestedLines) {
            baseProductIds.add(line.getProductId());
            if (line.getSelectedOptions() == null) {
                continue;
            }
            for (CreateShopOrderSelectedOptionDTO opt : line.getSelectedOptions()) {
                optionProductIds.add(opt.getOptionProductId());
            }
        }

        Map<String, ShopProduct> baseProductsById = loadProducts(baseProductIds);
        if (baseProductsById.size() != baseProductIds.size()) {
            throw new IllegalArgumentException("One or more base products are unknown or inactive");
        }

        Map<String, ShopProduct> optionProductsById = loadProducts(optionProductIds);
        if (!optionProductIds.isEmpty() && optionProductsById.size() != optionProductIds.size()) {
            throw new IllegalArgumentException("One or more selected options are unknown or inactive");
        }

        List<ShopOrderLineItem> items = new ArrayList<>();
        long subtotal = 0;
        for (CreateShopOrderLineDTO lineReq : requestedLines) {
            ShopProduct p = baseProductsById.get(lineReq.getProductId());
            if (p == null) {
                throw new IllegalArgumentException("Base product not found: " + lineReq.getProductId());
            }
            assertProductInCity(p, cityId);
            int qty = lineReq.getQuantity();

            List<ShopOrderSelectedOptionSnapshot> selectedOptionSnapshots = new ArrayList<>();
            long selectedOptionsUnitDelta = 0L;
            List<CreateShopOrderSelectedOptionDTO> selectedOptions =
                    lineReq.getSelectedOptions() != null ? lineReq.getSelectedOptions() : List.of();
            for (CreateShopOrderSelectedOptionDTO selected : selectedOptions) {
                ShopProduct optProduct = optionProductsById.get(selected.getOptionProductId());
                if (optProduct == null) {
                    throw new IllegalArgumentException("Selected option not found: " + selected.getOptionProductId());
                }
                if (!isOptionAllowedForProduct(p, optProduct.getId())) {
                    throw new IllegalArgumentException("Option is not allowed for this product: " + optProduct.getId());
                }
                assertProductInCity(optProduct, cityId);
                if (optProduct.getCategory() != ShopProductCategory.extras) {
                    throw new IllegalArgumentException("Selected option must be from extras catalog: " + optProduct.getId());
                }
                int optQty = selected.getQuantity() > 0 ? selected.getQuantity() : 1;
                long optDelta = optProduct.getPriceCents() * optQty;
                selectedOptionsUnitDelta += optDelta;
                selectedOptionSnapshots.add(new ShopOrderSelectedOptionSnapshot()
                        .setGroupId(selected.getGroupId())
                        .setGroupNameSnapshot(selected.getGroupId())
                        .setOptionId(optProduct.getId())
                        .setOptionNameSnapshot(resolveNameSnapshot(optProduct, locale))
                        .setQuantity(optQty)
                        .setPriceDeltaCents(optDelta));
            }

            long baseUnit = ShopProductPickupPricing.resolveBaseUnitPriceCents(p, fulfillmentChannel);
            long unit = baseUnit + selectedOptionsUnitDelta;
            long line = unit * qty;
            subtotal += line;
            ShopOrderLineItem item = new ShopOrderLineItem()
                    .setProductId(p.getId())
                    .setQuantity(qty)
                    .setBaseUnitPriceCents(baseUnit)
                    .setSelectedOptionsUnitDeltaCents(selectedOptionsUnitDelta)
                    .setUnitPriceCents(unit)
                    .setLineTotalCents(line)
                    .setNameSnapshot(resolveNameSnapshot(p, locale));
            if (!selectedOptionSnapshots.isEmpty()) {
                item.setSelectedOptions(selectedOptionSnapshots);
            }
            items.add(item);
        }

        Map<String, ShopProduct> allProductsById = new LinkedHashMap<>(baseProductsById);
        allProductsById.putAll(optionProductsById);
        return new BuiltLines(items, subtotal, allProductsById);
    }

    private Map<String, ShopProduct> loadProducts(Set<String> ids) {
        Map<String, ShopProduct> byId = new LinkedHashMap<>();
        if (ids == null || ids.isEmpty()) {
            return byId;
        }
        for (ShopProduct p : shopProductRepository.findByIdInAndActiveTrue(ids)) {
            byId.put(p.getId(), p);
        }
        return byId;
    }

    static void assertProductInCity(ShopProduct p, String cityId) {
        if (p.isAllCities()) {
            return;
        }
        List<String> ids = p.getCityIds();
        if (ids == null || ids.stream().noneMatch(pc -> ShopCityAliases.sameCity(pc, cityId))) {
            throw new IllegalArgumentException("Product " + p.getId() + " is not available in city " + cityId);
        }
    }

    static String resolveNameSnapshot(ShopProduct p) {
        return resolveNameSnapshot(p, null);
    }

    static String resolveNameSnapshot(ShopProduct p, String locale) {
        if (p.getNames() == null || p.getNames().isEmpty()) {
            return p.getId();
        }
        String picked = CatalogLocales.pick(p.getNames(), locale);
        return picked != null ? picked : p.getId();
    }

    static boolean isOptionAllowedForProduct(ShopProduct baseProduct, String optionProductId) {
        List<String> rules = baseProduct.getAllowedExtraOptionProductIds() != null
                ? baseProduct.getAllowedExtraOptionProductIds()
                : List.of();
        if (rules.isEmpty()) {
            return false;
        }
        boolean allowAll = false;
        Set<String> includes = new HashSet<>();
        Set<String> excludes = new HashSet<>();
        for (String raw : rules) {
            if (raw == null || raw.isBlank()) continue;
            String rule = raw.trim();
            if ("*".equals(rule)) {
                allowAll = true;
                continue;
            }
            if (rule.startsWith("-") && rule.length() > 1) {
                excludes.add(rule.substring(1));
                continue;
            }
            includes.add(rule);
        }
        if (excludes.contains(optionProductId)) {
            return false;
        }
        return allowAll || includes.contains(optionProductId);
    }
}
