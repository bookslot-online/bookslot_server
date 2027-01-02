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
@Document(collection = "shop_order_workflow_events")
public class ShopOrderWorkflowEvent {

    @Id
    private String id;

    private String orderId;
    private ShopOrderWorkflowEventType eventType;
    private ShopFulfillmentStatus fromStatus;
    private ShopFulfillmentStatus toStatus;
    private String actorLogin;
    private LocalDateTime occurredAt;

    private ShopOrderCancellationReasonType cancellationReasonType;
    private String cancellationReasonDescription;
    /** Staff who cancelled the order (snapshot on restore events). */
    private String cancelledByLogin;

    private String assignedCourierLogin;
    private String linePackedProductId;
    private Boolean linePacked;

    private ShopPaymentStatus paymentStatusFrom;
    private ShopPaymentStatus paymentStatusTo;
    /** Free-text detail (e.g. channel / fee change). */
    private String detail;
}
