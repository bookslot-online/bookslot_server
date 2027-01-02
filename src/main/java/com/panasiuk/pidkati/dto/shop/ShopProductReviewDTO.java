package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopProductReview;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

@Getter
@Setter
@Accessors(chain = true)
public class ShopProductReviewDTO {

    private String id;
    private String productId;
    private String authorLogin;
    private String authorName;
    private int rating;
    private String text;
    private LocalDateTime createdAt;
    /** True when the author has placed at least one order containing this product. */
    private boolean verifiedPurchase;

    public static ShopProductReviewDTO fromEntity(ShopProductReview r) {
        return fromEntity(r, false);
    }

    public static ShopProductReviewDTO fromEntity(ShopProductReview r, boolean verifiedPurchase) {
        return new ShopProductReviewDTO()
                .setId(r.getId())
                .setProductId(r.getProductId())
                .setAuthorLogin(r.getAuthorLogin())
                .setAuthorName(r.getAuthorName())
                .setRating(r.getRating())
                .setText(r.getText())
                .setCreatedAt(r.getCreatedAt())
                .setVerifiedPurchase(verifiedPurchase);
    }
}

