package com.panasiuk.pidkati.service.shop;

import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ShopProductReviewStatsLookup {

    private final MongoTemplate mongoTemplate;

    public Map<String, ProductReviewStats> statsForProducts(Collection<String> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("productId").in(productIds).and("active").is(true)),
                Aggregation.group("productId")
                        .avg("rating")
                        .as("averageRating")
                        .count()
                        .as("reviewCount"));
        AggregationResults<Document> results =
                mongoTemplate.aggregate(aggregation, "shop_product_reviews", Document.class);
        Map<String, ProductReviewStats> stats = new HashMap<>();
        for (Document doc : results.getMappedResults()) {
            String productId = doc.getString("_id");
            if (productId == null || productId.isBlank()) {
                continue;
            }
            Number avg = doc.get("averageRating", Number.class);
            Number count = doc.get("reviewCount", Number.class);
            double average = avg != null ? avg.doubleValue() : 0.0;
            int reviewCount = count != null ? count.intValue() : 0;
            stats.put(productId, new ProductReviewStats(average, reviewCount));
        }
        return stats;
    }

    public record ProductReviewStats(double averageRating, int reviewCount) {}
}
