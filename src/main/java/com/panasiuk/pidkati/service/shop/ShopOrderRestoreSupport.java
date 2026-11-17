package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderLineItem;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

final class ShopOrderRestoreSupport {

    private ShopOrderRestoreSupport() {
    }

    static ShopFulfillmentStatus resolveStatusBeforeCancellation(ShopOrder order) {
        if (order.getFulfillmentStatusBeforeCancellation() != null) {
            return order.getFulfillmentStatusBeforeCancellation();
        }
        if (order.getEnteredOutForDeliveryAt() != null) {
            return ShopFulfillmentStatus.OUT_FOR_DELIVERY;
        }
        if (StringUtils.isNotBlank(order.getAssignedCourierLogin())) {
            return ShopFulfillmentStatus.OUT_FOR_DELIVERY;
        }
        if (order.getEnteredReadyForPickupAt() != null) {
            return ShopFulfillmentStatus.READY_FOR_PICKUP;
        }
        if (order.getEnteredPreparingAt() != null) {
            return ShopFulfillmentStatus.PREPARING;
        }
        if (hasAnyPackedLine(order)) {
            return ShopFulfillmentStatus.PREPARING;
        }
        return ShopFulfillmentStatus.NEW;
    }

    static void applyRestoredOrderFields(ShopOrder order, ShopFulfillmentStatus target) {
        if (target == ShopFulfillmentStatus.NEW || target == ShopFulfillmentStatus.PREPARING) {
            clearLinePacking(order);
        }
        if (target != ShopFulfillmentStatus.OUT_FOR_DELIVERY) {
            order.setAssignedCourierLogin(null);
        }
    }

    private static void clearLinePacking(ShopOrder order) {
        List<ShopOrderLineItem> items = order.getItems();
        if (items == null) {
            return;
        }
        for (ShopOrderLineItem item : items) {
            item.setPackedByVenue(false);
        }
    }

    private static boolean hasAnyPackedLine(ShopOrder order) {
        List<ShopOrderLineItem> items = order.getItems();
        if (items == null || items.isEmpty()) {
            return false;
        }
        return items.stream().anyMatch(ShopOrderLineItem::isPackedByVenue);
    }
}
