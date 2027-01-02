package com.panasiuk.pidkati.repository.shop;

import com.panasiuk.pidkati.model.shop.ShopPromoCode;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ShopPromoCodeRepository extends MongoRepository<ShopPromoCode, String> {

    Optional<ShopPromoCode> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    java.util.List<ShopPromoCode> findByCityId(String cityId);
}
