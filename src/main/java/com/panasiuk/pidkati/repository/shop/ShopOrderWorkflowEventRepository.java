package com.panasiuk.pidkati.repository.shop;

import com.panasiuk.pidkati.model.shop.ShopOrderWorkflowEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ShopOrderWorkflowEventRepository extends MongoRepository<ShopOrderWorkflowEvent, String> {

    List<ShopOrderWorkflowEvent> findByOrderIdOrderByOccurredAtAsc(String orderId);

    /** All workflow events for the given order ids (used by staff-attributed analytics). */
    List<ShopOrderWorkflowEvent> findByOrderIdIn(Collection<String> orderIds);

    /** Cancellation events that occurred in [from, to] — used to attribute cancellations to the acting staff. */
    List<ShopOrderWorkflowEvent> findByEventTypeAndOccurredAtBetween(
            com.panasiuk.pidkati.model.shop.ShopOrderWorkflowEventType eventType,
            LocalDateTime from,
            LocalDateTime to);
}
