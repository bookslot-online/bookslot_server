package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.AppliedPromoCodeDTO;
import com.panasiuk.pidkati.dto.shop.ValidatePromoCodeResponseDTO;
import com.panasiuk.pidkati.model.shop.ShopPromoCode;
import com.panasiuk.pidkati.model.shop.ShopPromoDiscountType;
import com.panasiuk.pidkati.model.shop.ShopPromoRedemption;
import com.panasiuk.pidkati.repository.shop.ShopPromoCodeRepository;
import com.panasiuk.pidkati.repository.shop.ShopPromoRedemptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShopPromoCodeServiceTest {

    @Mock private ShopPromoCodeRepository shopPromoCodeRepository;
    @Mock private ShopPromoRedemptionRepository shopPromoRedemptionRepository;
    @Mock private MongoTemplate mongoTemplate;

    private ShopPromoCodeService service;

    @BeforeEach
    void setUp() {
        service = new ShopPromoCodeService(shopPromoCodeRepository, shopPromoRedemptionRepository, mongoTemplate);
    }

    @Test
    void validate_allowsLastRemainingUse() {
        ShopPromoCode promo = activePromo()
                .setMaxTotalUses(1)
                .setTotalUsesCount(0);

        when(shopPromoCodeRepository.findByCodeIgnoreCase("SUMMER300")).thenReturn(Optional.of(promo));

        ValidatePromoCodeResponseDTO result = service.validate("SUMMER300", "cz_praha", "cz_praha_vrsovice", 76_900, 25_000, "user-1");

        assertThat(result.isValid()).isTrue();
        assertThat(result.getDiscountCents()).isEqualTo(30_000);
    }

    @Test
    void apply_succeedsWhenIncrementingToMaxTotalUses() {
        ShopPromoCode stored = activePromo()
                .setMaxTotalUses(1)
                .setTotalUsesCount(0);
        ShopPromoCode incremented = activePromo()
                .setMaxTotalUses(1)
                .setTotalUsesCount(1);

        when(shopPromoCodeRepository.findByCodeIgnoreCase("SUMMER300")).thenReturn(Optional.of(stored));
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(ShopPromoCode.class)))
                .thenReturn(incremented);
        when(shopPromoRedemptionRepository.save(any(ShopPromoRedemption.class))).thenAnswer(inv -> inv.getArgument(0));

        AppliedPromoCodeDTO applied = service.apply(
                "SUMMER300", "cz_praha", "cz_praha_vrsovice", "order-1", "user-1", "user@example.com", 76_900, 25_000);

        assertThat(applied.getCode()).isEqualTo("SUMMER300");
        assertThat(applied.getDiscountCents()).isEqualTo(30_000);

        ArgumentCaptor<ShopPromoRedemption> redemptionCaptor = ArgumentCaptor.forClass(ShopPromoRedemption.class);
        verify(shopPromoRedemptionRepository).save(redemptionCaptor.capture());
        assertThat(redemptionCaptor.getValue().getOrderId()).isEqualTo("order-1");
    }

    private static ShopPromoCode activePromo() {
        return new ShopPromoCode()
                .setId("promo-1")
                .setCityId("cz_praha")
                .setBranchId("cz_praha_vrsovice")
                .setCode("SUMMER300")
                .setDiscountType(ShopPromoDiscountType.FIXED_CENTS)
                .setDiscountValue(30_000)
                .setActive(true);
    }
}
