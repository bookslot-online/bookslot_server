package com.panasiuk.pidkati.repository.shop;

import com.panasiuk.pidkati.model.shop.ShopPromoRedemption;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ShopPromoRedemptionRepository extends MongoRepository<ShopPromoRedemption, String> {

    long countByPromoCodeIdAndCustomerUserId(String promoCodeId, String customerUserId);

    java.util.Optional<ShopPromoRedemption> findByOrderId(String orderId);
}
