package com.panasiuk.pidkati.model.shop;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "shop_product_reviews")
public class ShopProductReview {

    @Id
    private String id;

    private String productId;
    private String authorLogin;
    private String authorName;
    private int rating;
    private String text;
    private boolean active = true;
    private LocalDateTime createdAt;
}

