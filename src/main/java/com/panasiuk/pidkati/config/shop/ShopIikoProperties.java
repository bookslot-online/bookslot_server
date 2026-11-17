package com.panasiuk.pidkati.config.shop;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "shop.iiko")
public class ShopIikoProperties {
    private boolean enabled = false;
    /** When true, order creation fails if iiko export fails. */
    private boolean strict = true;
    private String baseUrl = "https://api-ru.iiko.services";
    private String apiLogin;
    private String organizationId;
    private String terminalGroupId;
    /** Optional iiko order type id; if omitted iiko default is used. */
    private String orderTypeId;
    /** Optional iiko menu id for external menu-based setups. */
    private String menuId;
    /** Payment type id for CASH_ON_DELIVERY orders. */
    private String cashPaymentTypeId;
    /** Payment type id for online CARD orders. */
    private String cardPaymentTypeId;
    /** Payment type id for TERMINAL_ON_DELIVERY orders (iiko kind Card). */
    private String terminalPaymentTypeId;
}
