package com.panasiuk.pidkati.repository.shop;

import com.panasiuk.pidkati.model.shop.ShopProductReview;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ShopProductReviewRepository extends MongoRepository<ShopProductReview, String> {

    List<ShopProductReview> findByProductIdAndActiveTrueOrderByCreatedAtDesc(String productId);

    List<ShopProductReview> findByProductIdAndAuthorLoginAndActiveTrueOrderByCreatedAtDesc(String productId, String authorLogin);

    Optional<ShopProductReview> findFirstByProductIdAndAuthorLoginOrderByCreatedAtDesc(String productId, String authorLogin);
}

