package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.shop.ShopFulfillmentProperties;
import com.panasiuk.pidkati.dto.shop.DeliveryAddressDTO;
import com.panasiuk.pidkati.exception.ShopFulfillmentScheduleException;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentScheduleReason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopFulfillmentScheduleServiceTest {

    private static final ZoneId PRAGUE = ZoneId.of("Europe/Prague");
    private static final Instant NOW = ZonedDateTime.of(2026, 8, 16, 12, 0, 0, 0, PRAGUE).toInstant();

    private ShopFulfillmentScheduleService service;

    @BeforeEach
    void setUp() {
        ShopFulfillmentProperties properties = new ShopFulfillmentProperties();
        service = new ShopFulfillmentScheduleService(properties, Clock.fixed(NOW, PRAGUE));
    }

    @Test
    void pickupForcesZeroDeliveryFee() {
        assertThat(service.normalizeDeliveryFeeCents(ShopFulfillmentChannel.PICKUP, 8900L)).isZero();
        assertThat(service.normalizeDeliveryFeeCents(ShopFulfillmentChannel.DELIVERY, 8900L)).isEqualTo(8900L);
    }

    @Test
    void deliveryRequiresAddress() {
        DeliveryAddressDTO incomplete = new DeliveryAddressDTO();
        incomplete.setLine1("Kamenická 1");
        assertThatThrownBy(() -> service.assertDeliveryAddress(ShopFulfillmentChannel.DELIVERY, incomplete))
                .isInstanceOf(ShopFulfillmentScheduleException.class)
                .hasMessageContaining(ShopFulfillmentScheduleReason.DELIVERY_ADDRESS_REQUIRED.name());
        service.assertDeliveryAddress(ShopFulfillmentChannel.PICKUP, null);
    }

    @Test
    void asapDoesNotValidateSlot() {
        service.validateDesiredReadyAt("cz_praha", ShopFulfillmentChannel.DELIVERY, null);
    }

    @Test
    void acceptsAlignedFutureSlot() {
        Instant slot = ZonedDateTime.of(LocalDate.of(2026, 8, 16), LocalTime.of(18, 0), PRAGUE).toInstant();
        service.validateDesiredReadyAt("cz_praha", ShopFulfillmentChannel.DELIVERY, slot);
    }

    @Test
    void rejectsTooSoon() {
        Instant slot = ZonedDateTime.of(LocalDate.of(2026, 8, 16), LocalTime.of(13, 45), PRAGUE).toInstant();
        assertThatThrownBy(() -> service.validateDesiredReadyAt("cz_praha", ShopFulfillmentChannel.DELIVERY, slot))
                .isInstanceOf(ShopFulfillmentScheduleException.class)
                .hasMessageContaining(ShopFulfillmentScheduleReason.SLOT_TOO_SOON.name());
    }

    @Test
    void acceptsSlotAtExactTwoHourLead() {
        Instant slot = ZonedDateTime.of(LocalDate.of(2026, 8, 16), LocalTime.of(14, 0), PRAGUE).toInstant();
        service.validateDesiredReadyAt("cz_praha", ShopFulfillmentChannel.DELIVERY, slot);
    }

    @Test
    void rejectsOutsideHours() {
        Instant slot = ZonedDateTime.of(LocalDate.of(2026, 8, 16), LocalTime.of(22, 30), PRAGUE).toInstant();
        assertThatThrownBy(() -> service.validateDesiredReadyAt("cz_praha", ShopFulfillmentChannel.DELIVERY, slot))
                .isInstanceOf(ShopFulfillmentScheduleException.class)
                .hasMessageContaining(ShopFulfillmentScheduleReason.OUTSIDE_HOURS.name());
        service.validateDesiredReadyAt("cz_praha", ShopFulfillmentChannel.PICKUP, slot);
    }

    @Test
    void rejectsUnalignedMinutes() {
        Instant slot = ZonedDateTime.of(LocalDate.of(2026, 8, 16), LocalTime.of(18, 7), PRAGUE).toInstant();
        assertThatThrownBy(() -> service.validateDesiredReadyAt("cz_praha", ShopFulfillmentChannel.DELIVERY, slot))
                .isInstanceOf(ShopFulfillmentScheduleException.class)
                .hasMessageContaining(ShopFulfillmentScheduleReason.NOT_ALIGNED.name());
    }
}
