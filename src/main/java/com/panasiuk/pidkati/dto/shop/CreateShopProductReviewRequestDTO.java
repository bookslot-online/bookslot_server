package com.panasiuk.pidkati.dto.shop;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateShopProductReviewRequestDTO {

    @NotBlank
    private String productId;

    @Min(1)
    @Max(5)
    private int rating;

    @NotBlank
    private String text;

    @Size(max = 80)
    private String authorName;
}

