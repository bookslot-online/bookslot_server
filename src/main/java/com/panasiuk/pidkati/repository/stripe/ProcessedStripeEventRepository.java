package com.panasiuk.pidkati.repository.stripe;

import com.panasiuk.pidkati.model.stripe.ProcessedStripeEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ProcessedStripeEventRepository extends MongoRepository<ProcessedStripeEvent, String> {
}
