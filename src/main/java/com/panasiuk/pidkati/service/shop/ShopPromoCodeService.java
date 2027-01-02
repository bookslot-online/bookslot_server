package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.AppliedPromoCodeDTO;
import com.panasiuk.pidkati.dto.shop.CreateShopPromoCodeRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopPromoCodeDTO;
import com.panasiuk.pidkati.dto.shop.UpdateShopPromoCodeRequestDTO;
import com.panasiuk.pidkati.dto.shop.ValidatePromoCodeResponseDTO;
import com.panasiuk.pidkati.model.shop.ShopPromoCode;
import com.panasiuk.pidkati.model.shop.ShopPromoDiscountType;
import com.panasiuk.pidkati.model.shop.ShopPromoRedemption;
import com.panasiuk.pidkati.repository.shop.ShopPromoCodeRepository;
import com.panasiuk.pidkati.repository.shop.ShopPromoRedemptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Validates, applies and manages promo codes. {@link #apply} performs an atomic increment of the
 * usage counter with a conditional filter so concurrent checkouts cannot exceed {@code maxTotalUses}.
 */
@Service
@RequiredArgsConstructor
public class ShopPromoCodeService {

    private final ShopPromoCodeRepository shopPromoCodeRepository;
    private final ShopPromoRedemptionRepository shopPromoRedemptionRepository;
    private final MongoTemplate mongoTemplate;

    /**
     * Validates a promo code against a prospective order without mutating anything. Used by the
     * live checkout preview.
     */
    public ValidatePromoCodeResponseDTO validate(
            String rawCode, String cityId, String branchId, long subtotalCents, long deliveryFeeCents, String customerUserId) {
        String code = normalizeCode(rawCode);
        ShopPromoCode promo = code == null ? null : shopPromoCodeRepository.findByCodeIgnoreCase(code).orElse(null);
        return validateInternal(promo, cityId, branchId, subtotalCents, deliveryFeeCents, customerUserId);
    }

    /**
     * Recomputes the discount for an already-applied promo when delivery fee or subtotal changes.
     * Does not increment usage. If the promo row is gone, the previous discount is capped to the new basket.
     */
    public long recomputeDiscountCents(
            String promoCodeId,
            long subtotalCents,
            long deliveryFeeCents,
            long fallbackDiscountCents) {
        if (promoCodeId == null || promoCodeId.isBlank()) {
            return Math.max(0L, fallbackDiscountCents);
        }
        return shopPromoCodeRepository.findById(promoCodeId)
                .map(promo -> computeDiscount(promo, subtotalCents, deliveryFeeCents))
                .orElseGet(() -> Math.min(
                        Math.max(0L, fallbackDiscountCents),
                        Math.max(0L, subtotalCents + deliveryFeeCents)));
    }

    /**
     * Atomically applies a promo code to an order: increments {@code totalUsesCount} (rejecting if
     * the cap is hit), re-validates the remaining rules, and records a redemption. Returns the
     * snapshot to persist on the order totals.
     */
    public AppliedPromoCodeDTO apply(
            String rawCode,
            String cityId,
            String branchId,
            String orderId,
            String customerUserId,
            String customerLogin,
            long subtotalCents,
            long deliveryFeeCents) {
        String code = normalizeCode(rawCode);
        if (code == null) {
            throw new IllegalArgumentException("promoCode is required");
        }
        ShopPromoCode promo = shopPromoCodeRepository.findByCodeIgnoreCase(code).orElse(null);
        if (promo == null || !promo.isActive()) {
            throw new IllegalArgumentException("Invalid or inactive promo code: " + code);
        }
        if (!sameScope(promo, cityId, branchId)) {
            throw new IllegalArgumentException("Promo code not applicable to this venue: " + code);
        }

        // Atomic guard against the total-usage cap. The filter only matches while there is still
        // budget, so a concurrent apply that exhausts the last slot makes the next return null.
        Criteria capCriteria = Criteria.where("code").is(promo.getCode()).and("active").is(true);
        if (promo.getMaxTotalUses() != null) {
            capCriteria.and("totalUsesCount").lt(promo.getMaxTotalUses());
        }
        ShopPromoCode incremented = mongoTemplate.findAndModify(
                Query.query(capCriteria),
                new Update().inc("totalUsesCount", 1),
                FindAndModifyOptions.options().returnNew(true),
                ShopPromoCode.class);
        if (incremented == null) {
            throw new IllegalArgumentException("Promo code usage limit reached: " + code);
        }

        // Re-validate the non-atomic rules with the post-increment state. The total-usage cap was
        // already enforced atomically above, so skip the preview-style cap check here.
        ValidatePromoCodeResponseDTO result = validateInternal(
                incremented, cityId, branchId, subtotalCents, deliveryFeeCents, customerUserId, true);
        if (!result.isValid()) {
            // Roll back the speculative increment — this code is not actually redeemable here.
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(incremented.getId())),
                    new Update().inc("totalUsesCount", -1),
                    ShopPromoCode.class);
            throw new IllegalArgumentException("Promo code rejected: " + result.getReason());
        }

        ShopPromoRedemption redemption = new ShopPromoRedemption()
                .setPromoCodeId(incremented.getId())
                .setCode(incremented.getCode())
                .setCustomerUserId(customerUserId)
                .setCustomerLogin(customerLogin)
                .setOrderId(orderId)
                .setAppliedAt(LocalDateTime.now())
                .setDiscountType(incremented.getDiscountType())
                .setDiscountCents(result.getDiscountCents());
        shopPromoRedemptionRepository.save(redemption);

        return new AppliedPromoCodeDTO()
                .setPromoCodeId(incremented.getId())
                .setCode(incremented.getCode())
                .setDiscountType(incremented.getDiscountType())
                .setDiscountCents(result.getDiscountCents());
    }

    public void releaseForOrder(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            return;
        }
        shopPromoRedemptionRepository.findByOrderId(orderId).ifPresent(redemption -> {
            shopPromoRedemptionRepository.delete(redemption);
            if (redemption.getPromoCodeId() != null) {
                mongoTemplate.updateFirst(
                        Query.query(Criteria.where("_id").is(redemption.getPromoCodeId())),
                        new Update().inc("totalUsesCount", -1),
                        ShopPromoCode.class);
            }
        });
    }

    /**
     * List promo codes, optionally scoped to a city. {@code actorCityId == null} means a global
     * admin is browsing — return codes for all cities.
     */
    public List<ShopPromoCodeDTO> list(String actorCityId) {
        if (actorCityId == null) {
            return shopPromoCodeRepository.findAll().stream().map(this::toDto).toList();
        }
        String normalized = ShopCityAliases.normalize(actorCityId);
        return shopPromoCodeRepository.findByCityId(normalized).stream().map(this::toDto).toList();
    }

    public Optional<ShopPromoCodeDTO> get(String id, String actorCityId) {
        return shopPromoCodeRepository.findById(id)
                .filter(p -> actorCityId == null || ShopCityAliases.sameCity(p.getCityId(), actorCityId))
                .map(this::toDto);
    }

    public ShopPromoCodeDTO create(CreateShopPromoCodeRequestDTO request, String actorCityId, String actorBranchId,
                                   boolean canChooseScope) {
        String code = normalizeCode(request.getCode());
        if (code == null) {
            throw new IllegalArgumentException("code is required");
        }
        // Only SUPERADMIN may choose the city/branch; everyone else is locked to their own.
        String cityId;
        String branchId;
        if (canChooseScope) {
            cityId = actorCityId != null ? actorCityId : ShopCityAliases.normalize(request.getCityId());
            branchId = normalizeBranch(request.getBranchId());
        } else {
            cityId = actorCityId != null ? actorCityId : ShopCityAliases.normalize(request.getCityId());
            branchId = normalizeBranch(actorBranchId);
        }
        if (cityId == null || cityId.isBlank()) {
            throw new IllegalArgumentException("cityId is required");
        }
        String currency = ShopCurrency.forCityIdOrDefault(cityId);
        validateDiscountValue(request.getDiscountType(), request.getDiscountValue());
        if (shopPromoCodeRepository.existsByCodeIgnoreCase(code)) {
            throw new IllegalArgumentException("Promo code already exists: " + code);
        }
        ShopPromoCode promo = new ShopPromoCode()
                .setCityId(cityId)
                .setBranchId(branchId)
                .setCurrency(currency)
                .setCode(code)
                .setDiscountType(request.getDiscountType())
                .setDiscountValue(request.getDiscountValue())
                .setValidFrom(request.getValidFrom())
                .setValidUntil(request.getValidUntil())
                .setMaxTotalUses(request.getMaxTotalUses())
                .setMaxUsesPerCustomer(request.getMaxUsesPerCustomer())
                .setMinSubtotalCents(request.getMinSubtotalCents())
                .setActive(request.isActive())
                .setTotalUsesCount(0L);
        return toDto(shopPromoCodeRepository.save(promo));
    }

    public ShopPromoCodeDTO update(String id, UpdateShopPromoCodeRequestDTO request, String actorCityId,
                                    String actorBranchId, boolean canChooseScope) {
        String code = normalizeCode(request.getCode());
        if (code == null) {
            throw new IllegalArgumentException("code is required");
        }
        validateDiscountValue(request.getDiscountType(), request.getDiscountValue());
        ShopPromoCode promo = shopPromoCodeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Promo code not found: " + id));
        // VENUE staff may only modify codes owned by their city.
        if (actorCityId != null && !ShopCityAliases.sameCity(promo.getCityId(), actorCityId)) {
            throw new IllegalArgumentException("Promo code not found: " + id);
        }
        if (!promo.getCode().equalsIgnoreCase(code) && shopPromoCodeRepository.existsByCodeIgnoreCase(code)) {
            throw new IllegalArgumentException("Promo code already exists: " + code);
        }
        if (canChooseScope) {
            // SUPERADMIN may reassign city (and currency) and branch via the body.
            if (request.getCityId() != null && !request.getCityId().isBlank()) {
                String newCity = ShopCityAliases.normalize(request.getCityId());
                if (!ShopCityAliases.sameCity(promo.getCityId(), newCity)) {
                    promo.setCityId(newCity).setCurrency(ShopCurrency.forCityIdOrDefault(newCity));
                }
            }
            promo.setBranchId(normalizeBranch(request.getBranchId()));
        } else {
            // Non-superadmin: branch is locked to their working branch (cannot be changed).
            promo.setBranchId(normalizeBranch(actorBranchId));
        }
        promo.setCode(code)
                .setDiscountType(request.getDiscountType())
                .setDiscountValue(request.getDiscountValue())
                .setValidFrom(request.getValidFrom())
                .setValidUntil(request.getValidUntil())
                .setMaxTotalUses(request.getMaxTotalUses())
                .setMaxUsesPerCustomer(request.getMaxUsesPerCustomer())
                .setMinSubtotalCents(request.getMinSubtotalCents())
                .setActive(request.isActive());
        return toDto(shopPromoCodeRepository.save(promo));
    }

    public void delete(String id, String actorCityId) {
        ShopPromoCode promo = shopPromoCodeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Promo code not found: " + id));
        if (actorCityId != null && !ShopCityAliases.sameCity(promo.getCityId(), actorCityId)) {
            throw new IllegalArgumentException("Promo code not found: " + id);
        }
        shopPromoCodeRepository.delete(promo);
    }

    // --- internals ------------------------------------------------------------

    private ValidatePromoCodeResponseDTO validateInternal(
            ShopPromoCode promo, String cityId, String branchId, long subtotalCents, long deliveryFeeCents, String customerUserId) {
        return validateInternal(promo, cityId, branchId, subtotalCents, deliveryFeeCents, customerUserId, false);
    }

    private ValidatePromoCodeResponseDTO validateInternal(
            ShopPromoCode promo,
            String cityId,
            String branchId,
            long subtotalCents,
            long deliveryFeeCents,
            String customerUserId,
            boolean usageSlotAlreadyReserved) {
        ValidatePromoCodeResponseDTO response = new ValidatePromoCodeResponseDTO();
        if (promo == null) {
            return response.setReason(ValidatePromoCodeResponseDTO.PromoInvalidReason.NOT_FOUND);
        }
        if (cityId != null && promo.getCityId() != null && !sameScope(promo, cityId, branchId)) {
            return response.setReason(ValidatePromoCodeResponseDTO.PromoInvalidReason.VENUE_NOT_APPLICABLE);
        }
        if (!promo.isActive()) {
            return response.setReason(ValidatePromoCodeResponseDTO.PromoInvalidReason.INACTIVE);
        }
        LocalDateTime now = LocalDateTime.now();
        if (promo.getValidFrom() != null && now.isBefore(promo.getValidFrom())) {
            return response.setReason(ValidatePromoCodeResponseDTO.PromoInvalidReason.EXPIRED);
        }
        if (promo.getValidUntil() != null && !now.isBefore(promo.getValidUntil())) {
            return response.setReason(ValidatePromoCodeResponseDTO.PromoInvalidReason.EXPIRED);
        }
        if (promo.getMinSubtotalCents() != null && subtotalCents < promo.getMinSubtotalCents()) {
            return response.setReason(ValidatePromoCodeResponseDTO.PromoInvalidReason.BELOW_MIN_SUBTOTAL);
        }
        if (!usageSlotAlreadyReserved
                && promo.getMaxTotalUses() != null
                && promo.getTotalUsesCount() >= promo.getMaxTotalUses()) {
            return response.setReason(ValidatePromoCodeResponseDTO.PromoInvalidReason.USAGE_CAP_REACHED);
        }
        if (promo.getMaxUsesPerCustomer() != null && customerUserId != null && !customerUserId.isBlank()) {
            long used = shopPromoRedemptionRepository.countByPromoCodeIdAndCustomerUserId(promo.getId(), customerUserId);
            if (used >= promo.getMaxUsesPerCustomer()) {
                return response.setReason(ValidatePromoCodeResponseDTO.PromoInvalidReason.PER_CUSTOMER_CAP_REACHED);
            }
        }
        long discount = computeDiscount(promo, subtotalCents, deliveryFeeCents);
        return response.setValid(true)
                .setDiscountType(promo.getDiscountType())
                .setDiscountCents(discount)
                .setDescription(describe(promo));
    }

    private long computeDiscount(ShopPromoCode promo, long subtotalCents, long deliveryFeeCents) {
        return switch (promo.getDiscountType()) {
            case FIXED_CENTS -> Math.min(Math.max(0L, promo.getDiscountValue()), Math.max(0L, subtotalCents));
            case PERCENT -> {
                long pct = Math.max(0L, Math.min(100L, promo.getDiscountValue()));
                yield Math.round(subtotalCents * pct / 100.0);
            }
            case FREE_DELIVERY -> Math.max(0L, deliveryFeeCents);
        };
    }

    private String describe(ShopPromoCode promo) {
        return switch (promo.getDiscountType()) {
            case FIXED_CENTS -> "−" + promo.getDiscountValue();
            case PERCENT -> "−" + promo.getDiscountValue() + "%";
            case FREE_DELIVERY -> "Free delivery";
        };
    }

    private void validateDiscountValue(ShopPromoDiscountType type, long value) {
        if (type == ShopPromoDiscountType.PERCENT && (value < 0 || value > 100)) {
            throw new IllegalArgumentException("Percent discount must be between 0 and 100");
        }
        if (value < 0) {
            throw new IllegalArgumentException("Discount value cannot be negative");
        }
    }

    private String normalizeCode(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        return trimmed.isBlank() ? null : trimmed.toUpperCase();
    }

    /** Normalizes a branch id: trimmed, or {@code null} when blank (meaning "all branches"). */
    private String normalizeBranch(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        return trimmed.isBlank() ? null : trimmed;
    }

    /**
     * Whether {@code promo} applies to the order's {@code (cityId, branchId)}: cities must match,
     * and when the promo is branch-scoped the order's branch must equal it (a null/blank order
     * branch never matches a branch-scoped promo).
     */
    private boolean sameScope(ShopPromoCode promo, String cityId, String branchId) {
        if (cityId != null && promo.getCityId() != null && !ShopCityAliases.sameCity(promo.getCityId(), cityId)) {
            return false;
        }
        if (promo.getBranchId() != null) {
            String orderBranch = normalizeBranch(branchId);
            return orderBranch != null && orderBranch.equals(promo.getBranchId());
        }
        return true;
    }

    private ShopPromoCodeDTO toDto(ShopPromoCode promo) {
        return new ShopPromoCodeDTO()
                .setId(promo.getId())
                .setCityId(ShopCityAliases.normalize(promo.getCityId()))
                .setBranchId(promo.getBranchId())
                .setCurrency(promo.getCurrency())
                .setCode(promo.getCode())
                .setDiscountType(promo.getDiscountType())
                .setDiscountValue(promo.getDiscountValue())
                .setValidFrom(promo.getValidFrom())
                .setValidUntil(promo.getValidUntil())
                .setMaxTotalUses(promo.getMaxTotalUses())
                .setMaxUsesPerCustomer(promo.getMaxUsesPerCustomer())
                .setMinSubtotalCents(promo.getMinSubtotalCents())
                .setActive(promo.isActive())
                .setTotalUsesCount(promo.getTotalUsesCount())
                .setCreatedAt(promo.getCreatedAt())
                .setUpdatedAt(promo.getUpdatedAt());
    }
}
