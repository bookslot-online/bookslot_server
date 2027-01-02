package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.shop.ShopIikoProperties;
import com.panasiuk.pidkati.model.shop.ShopCashChange;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderLineItem;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import com.panasiuk.pidkati.model.shop.ShopProduct;
import com.panasiuk.pidkati.model.users.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ShopIikoSyncService {

    private final ShopIikoProperties props;
    private final RestTemplate restTemplate;

    public void syncCreatedOrder(ShopOrder order, User user, Map<String, ShopProduct> productsById) {
        if (!props.isEnabled()) {
            return;
        }
        try {
            String token = requestAccessToken();
            Map<String, Object> createResponse = createDelivery(order, user, productsById, token);
            order.setIikoCorrelationId(stringOf(createResponse.get("correlationId")));
            Object orderInfo = createResponse.get("orderInfo");
            if (orderInfo instanceof Map<?, ?> map) {
                order.setIikoOrderId(stringOf(map.get("id")));
            }
            order.setIikoSyncError(null);
        } catch (RuntimeException ex) {
            order.setIikoSyncError(ex.getMessage());
            if (props.isStrict()) {
                throw ex;
            }
        }
    }

    private String requestAccessToken() {
        require(props.getApiLogin(), "shop.iiko.api-login");
        String url = normalizeBaseUrl() + "/api/1/access_token";
        Map<String, Object> body = Map.of("apiLogin", props.getApiLogin());
        @SuppressWarnings("unchecked")
        Map<String, Object> response = restTemplate.postForObject(
                url,
                new HttpEntity<>(body, jsonHeaders(null)),
                Map.class);
        if (response == null || !StringUtils.hasText(stringOf(response.get("token")))) {
            throw new IllegalStateException("iiko access token is missing in response");
        }
        return stringOf(response.get("token"));
    }

    private Map<String, Object> createDelivery(ShopOrder order, User user, Map<String, ShopProduct> productsById, String token) {
        require(props.getOrganizationId(), "shop.iiko.organization-id");
        require(props.getTerminalGroupId(), "shop.iiko.terminal-group-id");
        String url = normalizeBaseUrl() + "/api/1/deliveries/create";
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("organizationId", props.getOrganizationId());
        body.put("terminalGroupId", props.getTerminalGroupId());
        body.put("order", buildOrderPayload(order, user, productsById));

        @SuppressWarnings("unchecked")
        Map<String, Object> response = restTemplate.postForObject(
                url,
                new HttpEntity<>(body, jsonHeaders(token)),
                Map.class);
        if (response == null) {
            throw new IllegalStateException("iiko delivery create response is empty");
        }
        return response;
    }

    private Map<String, Object> buildOrderPayload(ShopOrder order, User user, Map<String, ShopProduct> productsById) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("externalNumber", order.getId());
        payload.put("phone", require(user.getPhone(), "user.phone"));
        payload.put("orderServiceType", "DeliveryByCourier");
        payload.put("customer", Map.of(
                "name", ((user.getFirstName() + " " + user.getLastName()).trim()),
                "type", "regular"
        ));
        payload.put("items", buildItems(order.getItems(), productsById));
        payload.put("payments", List.of(buildPayment(order)));
        if (StringUtils.hasText(props.getOrderTypeId())) {
            payload.put("orderTypeId", props.getOrderTypeId());
        }
        if (StringUtils.hasText(props.getMenuId())) {
            payload.put("menuId", props.getMenuId());
        }
        Map<String, Object> deliveryPoint = new LinkedHashMap<>();
        deliveryPoint.put("address", Map.of("street", Map.of("name", order.getDeliveryAddress().getLine1())));
        payload.put("deliveryPoint", deliveryPoint);
        String comment = buildOrderComment(order);
        if (StringUtils.hasText(comment)) {
            payload.put("comment", comment);
        }
        return payload;
    }

    static String buildOrderComment(ShopOrder order) {
        String note = order.getDeliveryAddress() != null ? order.getDeliveryAddress().getNote() : null;
        String changeLine = null;
        if (order.getPaymentMethod() == ShopPaymentMethod.CASH_ON_DELIVERY
                && order.getCashTenderedCents() != null
                && order.getTotals() != null) {
            long change = ShopCashChange.changeDueCents(
                    order.getCashTenderedCents(),
                    order.getTotals().getTotalCents());
            changeLine = ShopCashChange.commentLine(order.getCashTenderedCents(), change);
        }
        if (StringUtils.hasText(note) && StringUtils.hasText(changeLine)) {
            return note.trim() + " | " + changeLine;
        }
        if (StringUtils.hasText(changeLine)) {
            return changeLine;
        }
        return StringUtils.hasText(note) ? note.trim() : null;
    }

    private List<Map<String, Object>> buildItems(List<ShopOrderLineItem> items, Map<String, ShopProduct> productsById) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ShopOrderLineItem line : items) {
            ShopProduct product = productsById.get(line.getProductId());
            if (product == null || !StringUtils.hasText(product.getIikoProductId())) {
                throw new IllegalStateException("Missing iiko product id mapping for product: " + line.getProductId());
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", "Product");
            item.put("productId", product.getIikoProductId());
            item.put("amount", line.getQuantity());
            item.put("price", line.getUnitPriceCents() / 100.0d);
            result.add(item);
        }
        return result;
    }

    Map<String, Object> buildPayment(ShopOrder order) {
        ShopPaymentMethod method = order.getPaymentMethod();
        String paymentTypeId;
        String kind;
        String configKey;
        if (method == ShopPaymentMethod.CARD) {
            paymentTypeId = props.getCardPaymentTypeId();
            kind = "Card";
            configKey = "shop.iiko.card-payment-type-id";
        } else if (method == ShopPaymentMethod.TERMINAL_ON_DELIVERY) {
            paymentTypeId = props.getTerminalPaymentTypeId();
            kind = "Card";
            configKey = "shop.iiko.terminal-payment-type-id";
        } else if (method == ShopPaymentMethod.CASH_ON_DELIVERY) {
            paymentTypeId = props.getCashPaymentTypeId();
            kind = "Cash";
            configKey = "shop.iiko.cash-payment-type-id";
        } else {
            throw new IllegalStateException("Unsupported payment method for iiko: " + method);
        }
        require(paymentTypeId, configKey);
        return Map.of(
                "paymentTypeKind", kind,
                "paymentTypeId", paymentTypeId,
                "sum", order.getTotals().getTotalCents() / 100.0d
        );
    }

    private HttpHeaders jsonHeaders(String bearerToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (StringUtils.hasText(bearerToken)) {
            headers.setBearerAuth(bearerToken);
        }
        return headers;
    }

    private String normalizeBaseUrl() {
        String baseUrl = require(props.getBaseUrl(), "shop.iiko.base-url");
        if (baseUrl.endsWith("/")) {
            return baseUrl.substring(0, baseUrl.length() - 1);
        }
        return baseUrl;
    }

    private static String require(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException("Missing required iiko configuration: " + fieldName);
        }
        return value.trim();
    }

    private static String stringOf(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
