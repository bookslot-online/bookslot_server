package com.panasiuk.pidkati.repository.shop;

import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.shop.ShopProductCategory;
import com.panasiuk.pidkati.model.shop.ShopProductFilterCategory;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ShopProductRepository extends MongoRepository<ShopProduct, String> {

    @Query("{ 'active': true, 'category': ?1, $or: [ { 'allCities': true }, { 'cityIds': { $in: ?0 } } ] }")
    List<ShopProduct> findActiveByCityAndCategory(List<String> cityAliases, ShopProductCategory category);

    @Query("""
            {
              'active': true,
              'category': ?1,
              'filterCategories': ?2,
              $or: [ { 'allCities': true }, { 'cityIds': { $in: ?0 } } ]
            }
            """)
    List<ShopProduct> findActiveByCityCategoryAndFilter(
            List<String> cityAliases, ShopProductCategory category, ShopProductFilterCategory filterCategory);

    List<ShopProduct> findByIdInAndActiveTrue(Collection<String> ids);

    long count();
}
