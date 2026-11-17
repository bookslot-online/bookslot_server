package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.*;
import com.panasiuk.pidkati.repository.shop.ShopOrderWorkflowEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ShopOrderWorkflowRecorder {

    private final ShopOrderWorkflowEventRepository repository;

    public void recordOrderCreated(String orderId, String actorLogin) {
        save(new ShopOrderWorkflowEvent()
                .setOrderId(orderId)
                .setEventType(ShopOrderWorkflowEventType.ORDER_CREATED)
                .setToStatus(ShopFulfillmentStatus.NEW)
                .setActorLogin(actorLogin));
    }

    public void recordFulfillmentChanged(
            String orderId,
            ShopFulfillmentStatus from,
            ShopFulfillmentStatus to,
            String actorLogin) {
        if (from == to) {
            return;
        }
        save(new ShopOrderWorkflowEvent()
                .setOrderId(orderId)
                .setEventType(ShopOrderWorkflowEventType.FULFILLMENT_CHANGED)
                .setFromStatus(from)
                .setToStatus(to)
                .setActorLogin(actorLogin));
    }

    public void recordCancelled(
            String orderId,
            ShopFulfillmentStatus from,
            ShopOrderCancellationReasonType reasonType,
            String reasonDescription,
            String actorLogin) {
        save(new ShopOrderWorkflowEvent()
                .setOrderId(orderId)
                .setEventType(ShopOrderWorkflowEventType.ORDER_CANCELLED)
                .setFromStatus(from)
                .setToStatus(ShopFulfillmentStatus.CANCELLED)
                .setCancellationReasonType(reasonType)
                .setCancellationReasonDescription(reasonDescription)
                .setActorLogin(actorLogin));
    }

    public void recordCancellationRestored(
            String orderId,
            ShopFulfillmentStatus to,
            ShopOrderCancellationReasonType reasonType,
            String reasonDescription,
            String cancelledByLogin,
            String actorLogin) {
        save(new ShopOrderWorkflowEvent()
                .setOrderId(orderId)
                .setEventType(ShopOrderWorkflowEventType.CANCELLATION_RESTORED)
                .setFromStatus(ShopFulfillmentStatus.CANCELLED)
                .setToStatus(to)
                .setCancellationReasonType(reasonType)
                .setCancellationReasonDescription(reasonDescription)
                .setCancelledByLogin(cancelledByLogin)
                .setActorLogin(actorLogin));
    }

    public void recordCourierAssigned(String orderId, String courierLogin, String actorLogin) {
        save(new ShopOrderWorkflowEvent()
                .setOrderId(orderId)
                .setEventType(ShopOrderWorkflowEventType.COURIER_ASSIGNED)
                .setAssignedCourierLogin(courierLogin)
                .setActorLogin(actorLogin));
    }

    public void recordLinePackToggled(
            String orderId,
            String productId,
            boolean packed,
            String actorLogin) {
        save(new ShopOrderWorkflowEvent()
                .setOrderId(orderId)
                .setEventType(ShopOrderWorkflowEventType.LINE_PACK_TOGGLED)
                .setLinePackedProductId(productId)
                .setLinePacked(packed)
                .setActorLogin(actorLogin));
    }

    public void recordFulfillmentPlanChanged(String orderId, String actorLogin, String detail) {
        save(new ShopOrderWorkflowEvent()
                .setOrderId(orderId)
                .setEventType(ShopOrderWorkflowEventType.FULFILLMENT_PLAN_CHANGED)
                .setActorLogin(actorLogin)
                .setDetail(detail));
    }

    public void recordPaymentChanged(
            String orderId,
            ShopPaymentStatus from,
            ShopPaymentStatus to,
            String actorLogin) {
        if (from == to) {
            return;
        }
        save(new ShopOrderWorkflowEvent()
                .setOrderId(orderId)
                .setEventType(ShopOrderWorkflowEventType.PAYMENT_CHANGED)
                .setPaymentStatusFrom(from)
                .setPaymentStatusTo(to)
                .setActorLogin(actorLogin));
    }

    private void save(ShopOrderWorkflowEvent event) {
        event.setId(UUID.randomUUID().toString());
        event.setOccurredAt(LocalDateTime.now());
        repository.save(event);
    }
}
