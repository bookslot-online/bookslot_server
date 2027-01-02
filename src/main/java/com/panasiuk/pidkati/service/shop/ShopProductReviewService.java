package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.CreateShopProductReviewRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopProductReviewDTO;
import com.panasiuk.pidkati.dto.shop.UpdateShopProductReviewRequestDTO;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopProductReview;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.shop.ShopProductRepository;
import com.panasiuk.pidkati.repository.shop.ShopProductReviewRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class ShopProductReviewService {

    private final ShopProductReviewRepository reviewRepository;
    private final ShopProductRepository productRepository;
    private final ShopOrderRepository orderRepository;
    private final UserRepository userRepository;

    public List<ShopProductReviewDTO> listByProduct(String productId, int limit) {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("productId is required");
        }
        String normalizedProductId = productId.trim();
        int safeLimit = Math.max(1, Math.min(limit, 100));
        List<ShopProductReview> reviews = reviewRepository
                .findByProductIdAndActiveTrueOrderByCreatedAtDesc(normalizedProductId)
                .stream()
                .limit(safeLimit)
                .toList();
        Set<String> verifiedLogins = resolveVerifiedAuthorLogins(normalizedProductId, reviews);
        return reviews.stream()
                .map(review -> toDto(review, verifiedLogins.contains(review.getAuthorLogin())))
                .toList();
    }

    public ShopProductReviewDTO create(CreateShopProductReviewRequestDTO body, String authorLogin) {
        String productId = body.getProductId() != null ? body.getProductId().trim() : "";
        if (productId.isBlank()) {
            throw new IllegalArgumentException("productId is required");
        }
        if (productRepository.findById(productId).isEmpty()) {
            throw new IllegalArgumentException("Product not found: " + productId);
        }

        String authorName = resolveAuthorName(authorLogin, body.getAuthorName());

        // Enforce one active review per (productId, authorLogin): repeat submit updates existing review.
        List<ShopProductReview> activeReviews = reviewRepository
                .findByProductIdAndAuthorLoginAndActiveTrueOrderByCreatedAtDesc(productId, authorLogin);
        ShopProductReview review;
        if (!activeReviews.isEmpty()) {
            review = activeReviews.get(0);
            if (activeReviews.size() > 1) {
                List<ShopProductReview> toDeactivate = new ArrayList<>();
                for (int i = 1; i < activeReviews.size(); i++) {
                    ShopProductReview duplicate = activeReviews.get(i);
                    duplicate.setActive(false);
                    toDeactivate.add(duplicate);
                }
                if (!toDeactivate.isEmpty()) {
                    reviewRepository.saveAll(toDeactivate);
                }
            }
        } else {
            review = reviewRepository.findFirstByProductIdAndAuthorLoginOrderByCreatedAtDesc(productId, authorLogin)
                    .orElse(new ShopProductReview()
                            .setId(UUID.randomUUID().toString())
                            .setProductId(productId)
                            .setAuthorLogin(authorLogin)
                            .setCreatedAt(LocalDateTime.now()));
        }

        review.setAuthorName(authorName)
                .setRating(body.getRating())
                .setText(body.getText().trim())
                .setActive(true);

        ShopProductReview saved = reviewRepository.save(review);
        boolean verifiedPurchase = hasOrderedProduct(authorLogin, productId);
        return toDto(saved, verifiedPurchase);
    }

    public ShopProductReviewDTO updateOwn(String reviewId, UpdateShopProductReviewRequestDTO body, String authorLogin) {
        ShopProductReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Review not found"));
        if (!review.isActive()) {
            throw new ResponseStatusException(NOT_FOUND, "Review not found");
        }
        if (!authorLogin.equals(review.getAuthorLogin())) {
            throw new ResponseStatusException(FORBIDDEN, "You can edit only your reviews");
        }

        review.setRating(body.getRating());
        review.setText(body.getText().trim());
        String requestedAuthor = body.getAuthorName() != null ? body.getAuthorName().trim() : "";
        if (!requestedAuthor.isBlank()) {
            review.setAuthorName(requestedAuthor);
        } else {
            review.setAuthorName(resolveAuthorName(authorLogin, null));
        }

        ShopProductReview saved = reviewRepository.save(review);
        boolean verifiedPurchase = hasOrderedProduct(authorLogin, review.getProductId());
        return toDto(saved, verifiedPurchase);
    }

    public void deleteOwn(String reviewId, String authorLogin) {
        ShopProductReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Review not found"));
        if (!review.isActive()) {
            throw new ResponseStatusException(NOT_FOUND, "Review not found");
        }
        if (!authorLogin.equals(review.getAuthorLogin())) {
            throw new ResponseStatusException(FORBIDDEN, "You can delete only your reviews");
        }
        review.setActive(false);
        reviewRepository.save(review);
    }

    private ShopProductReviewDTO toDto(ShopProductReview review, boolean verifiedPurchase) {
        return ShopProductReviewDTO.fromEntity(review, verifiedPurchase);
    }

    private boolean hasOrderedProduct(String authorLogin, String productId) {
        if (authorLogin == null || authorLogin.isBlank() || productId == null || productId.isBlank()) {
            return false;
        }
        return orderRepository.existsByCustomerUserLoginAndItemsProductId(authorLogin.trim(), productId.trim());
    }

    private Set<String> resolveVerifiedAuthorLogins(String productId, List<ShopProductReview> reviews) {
        List<String> logins = reviews.stream()
                .map(ShopProductReview::getAuthorLogin)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(login -> !login.isBlank())
                .distinct()
                .toList();
        if (logins.isEmpty()) {
            return Set.of();
        }
        return orderRepository.findByCustomerUserLoginInAndItemsProductId(logins, productId).stream()
                .map(ShopOrder::getCustomerUserLogin)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(login -> !login.isBlank())
                .collect(Collectors.toCollection(HashSet::new));
    }

    private String resolveAuthorName(String authorLogin, String requestedAuthorName) {
        String requestedAuthor = requestedAuthorName != null ? requestedAuthorName.trim() : "";
        if (!requestedAuthor.isBlank()) {
            return requestedAuthor;
        }
        User user = userRepository.findById(authorLogin).orElse(null);
        if (user == null) {
            return "Guest";
        }
        String full = ((user.getFirstName() != null ? user.getFirstName().trim() : "") + " "
                + (user.getLastName() != null ? user.getLastName().trim() : "")).trim();
        return !full.isBlank() ? full : user.getLogin();
    }
}
