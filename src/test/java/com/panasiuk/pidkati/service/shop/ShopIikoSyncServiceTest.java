package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.shop.ShopIikoProperties;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderTotals;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopIikoSyncServiceTest {

    private ShopIikoProperties props;
    private ShopIikoSyncService service;

    @BeforeEach
    void setUp() {
        props = new ShopIikoProperties();
        props.setCashPaymentTypeId("cash-id");
        props.setCardPaymentTypeId("card-id");
        props.setTerminalPaymentTypeId("terminal-id");
        service = new ShopIikoSyncService(props, new RestTemplate());
    }

    @Test
    void buildPayment_cash() {
        Map<String, Object> payment = service.buildPayment(order(ShopPaymentMethod.CASH_ON_DELIVERY, 12_500));
        assertThat(payment)
                .containsEntry("paymentTypeKind", "Cash")
                .containsEntry("paymentTypeId", "cash-id")
                .containsEntry("sum", 125.0d);
    }

    @Test
    void buildPayment_onlineCard() {
        Map<String, Object> payment = service.buildPayment(order(ShopPaymentMethod.CARD, 10_000));
        assertThat(payment)
                .containsEntry("paymentTypeKind", "Card")
                .containsEntry("paymentTypeId", "card-id")
                .containsEntry("sum", 100.0d);
    }

    @Test
    void buildPayment_terminalUsesCardKindAndTerminalId() {
        Map<String, Object> payment = service.buildPayment(order(ShopPaymentMethod.TERMINAL_ON_DELIVERY, 9_900));
        assertThat(payment)
                .containsEntry("paymentTypeKind", "Card")
                .containsEntry("paymentTypeId", "terminal-id")
                .containsEntry("sum", 99.0d);
    }

    @Test
    void buildPayment_terminalRequiresConfiguredId() {
        props.setTerminalPaymentTypeId(null);
        assertThatThrownBy(() -> service.buildPayment(order(ShopPaymentMethod.TERMINAL_ON_DELIVERY, 100)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("shop.iiko.terminal-payment-type-id");
    }

    @Test
    void buildOrderComment_appendsCashChangeToNote() {
        ShopOrder order = order(ShopPaymentMethod.CASH_ON_DELIVERY, 75_000)
                .setCashTenderedCents(100_000L);
        order.getDeliveryAddress().setNote("Ring doorbell");
        assertThat(ShopIikoSyncService.buildOrderComment(order))
                .startsWith("Ring doorbell | ")
                .contains("1000 Kč")
                .contains("250 Kč");
    }

    private static ShopOrder order(ShopPaymentMethod method, long totalCents) {
        return new ShopOrder()
                .setPaymentMethod(method)
                .setTotals(new ShopOrderTotals().setTotalCents(totalCents))
                .setDeliveryAddress(new com.panasiuk.pidkati.model.shop.ShopDeliveryAddressSnapshot());
    }
}
