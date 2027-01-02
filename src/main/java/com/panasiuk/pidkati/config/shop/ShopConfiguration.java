package com.panasiuk.pidkati.config.shop;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({
        ShopStripeProperties.class,
        ShopIikoProperties.class,
        BookingProperties.class,
        CollectOnDeliveryLimitsProperties.class,
        ShopFulfillmentProperties.class
})
public class ShopConfiguration {
}
