package com.panasiuk.pidkati.repository.shop;

import com.panasiuk.pidkati.model.shop.ShopCustomerFeedback;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ShopCustomerFeedbackRepository extends MongoRepository<ShopCustomerFeedback, String> {

  List<ShopCustomerFeedback> findByAuthorLoginAndActiveTrueOrderByCreatedAtDesc(String authorLogin);

  List<ShopCustomerFeedback> findByActiveTrueOrderByCreatedAtDesc();

  List<ShopCustomerFeedback> findByCityIdAndActiveTrueOrderByCreatedAtDesc(String cityId);

  List<ShopCustomerFeedback> findByCityIdAndBranchIdAndActiveTrueOrderByCreatedAtDesc(String cityId, String branchId);

  List<ShopCustomerFeedback> findByBranchIdAndActiveTrueOrderByCreatedAtDesc(String branchId);

  Optional<ShopCustomerFeedback> findByIdAndActiveTrue(String id);
}
