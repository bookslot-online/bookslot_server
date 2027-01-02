package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.*;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

@Getter
@Setter
@Accessors(chain = true)
public class ShopOrderWorkflowEventDTO {

    private String id;
    private String orderId;
    private ShopOrderWorkflowEventType eventType;
    private ShopFulfillmentStatus fromStatus;
    private ShopFulfillmentStatus toStatus;
    private String actorLogin;
    private LocalDateTime occurredAt;
    private ShopOrderCancellationReasonType cancellationReasonType;
    private String cancellationReasonDescription;
    private String cancelledByLogin;
    private String assignedCourierLogin;
    private String linePackedProductId;
    private Boolean linePacked;
    private ShopPaymentStatus paymentStatusFrom;
    private ShopPaymentStatus paymentStatusTo;
    private String detail;

    public static ShopOrderWorkflowEventDTO fromEntity(ShopOrderWorkflowEvent event) {
        return new ShopOrderWorkflowEventDTO()
                .setId(event.getId())
                .setOrderId(event.getOrderId())
                .setEventType(event.getEventType())
                .setFromStatus(event.getFromStatus())
                .setToStatus(event.getToStatus())
                .setActorLogin(event.getActorLogin())
                .setOccurredAt(event.getOccurredAt())
                .setCancellationReasonType(event.getCancellationReasonType())
                .setCancellationReasonDescription(event.getCancellationReasonDescription())
                .setCancelledByLogin(event.getCancelledByLogin())
                .setAssignedCourierLogin(event.getAssignedCourierLogin())
                .setLinePackedProductId(event.getLinePackedProductId())
                .setLinePacked(event.getLinePacked())
                .setPaymentStatusFrom(event.getPaymentStatusFrom())
                .setPaymentStatusTo(event.getPaymentStatusTo())
                .setDetail(event.getDetail());
    }
}
