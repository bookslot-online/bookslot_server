package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.shop.ShopFulfillmentProperties;
import com.panasiuk.pidkati.dto.shop.DeliveryAddressDTO;
import com.panasiuk.pidkati.exception.ShopFulfillmentScheduleException;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentScheduleReason;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Validates requested fulfillment channel and optional scheduled ready time.
 * {@code desiredReadyAt == null} means as-soon-as-possible (no slot check).
 */
@Service
@RequiredArgsConstructor
public class ShopFulfillmentScheduleService {

    private final ShopFulfillmentProperties properties;
    private final Clock clock;

    public ShopFulfillmentChannel resolveChannel(ShopFulfillmentChannel raw) {
        return ShopFulfillmentChannel.orDelivery(raw);
    }

    /**
     * @return delivery fee to persist (always {@code 0} for pickup)
     */
    public long normalizeDeliveryFeeCents(ShopFulfillmentChannel channel, Long requestedFeeCents) {
        long fee = requestedFeeCents != null ? requestedFeeCents : 0L;
        if (fee < 0) {
            throw new IllegalArgumentException("deliveryFeeCents cannot be negative");
        }
        if (ShopFulfillmentChannel.orDelivery(channel).isPickup()) {
            return 0L;
        }
        return fee;
    }

    public void assertDeliveryAddress(ShopFulfillmentChannel channel, DeliveryAddressDTO address) {
        if (ShopFulfillmentChannel.orDelivery(channel).isPickup()) {
            return;
        }
        if (address == null || StringUtils.isBlank(address.getLine1())
                || StringUtils.isBlank(address.getCity())
                || StringUtils.isBlank(address.getPostalCode())) {
            throw new ShopFulfillmentScheduleException(ShopFulfillmentScheduleReason.DELIVERY_ADDRESS_REQUIRED);
        }
    }

    public void validateDesiredReadyAt(String cityId, ShopFulfillmentChannel channel, Instant desiredReadyAt) {
        if (desiredReadyAt == null) {
            return;
        }
        ShopFulfillmentChannel resolved = ShopFulfillmentChannel.orDelivery(channel);
        ZoneId zone = ShopCityTimeZones.ofCity(cityId);
        ZonedDateTime slot = desiredReadyAt.atZone(zone);
        int slotMinutes = Math.max(1, properties.getSlotMinutes());
        LocalTime localTime = slot.toLocalTime();
        if (slot.getSecond() != 0 || slot.getNano() != 0 || localTime.getMinute() % slotMinutes != 0) {
            throw new ShopFulfillmentScheduleException(ShopFulfillmentScheduleReason.NOT_ALIGNED);
        }

        ShopFulfillmentHours hours = ShopFulfillmentHours.forCity(cityId, resolved);
        if (!hours.contains(localTime)) {
            throw new ShopFulfillmentScheduleException(ShopFulfillmentScheduleReason.OUTSIDE_HOURS);
        }

        Instant now = clock.instant();
        Instant minAllowed = now.plusSeconds(Math.max(0, properties.getMinLeadMinutes()) * 60L);
        if (desiredReadyAt.isBefore(minAllowed)) {
            throw new ShopFulfillmentScheduleException(ShopFulfillmentScheduleReason.SLOT_TOO_SOON);
        }

        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate lastDay = today.plusDays(Math.max(0, properties.getMaxDaysAhead()));
        if (slot.toLocalDate().isAfter(lastDay)) {
            throw new ShopFulfillmentScheduleException(ShopFulfillmentScheduleReason.SLOT_TOO_FAR);
        }
    }
}
