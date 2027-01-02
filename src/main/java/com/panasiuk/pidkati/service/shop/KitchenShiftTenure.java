package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopVenueShift;
import com.panasiuk.pidkati.model.shop.ShopVenueShiftMember;
import org.apache.commons.lang3.StringUtils;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Inclusive-start / exclusive-end interval when a login held the {@code KITCHEN} role on a venue shift.
 * Analytics attributes kitchen work by intersecting these intervals with order stage timestamps —
 * not by workflow {@code actorLogin} (cashiers click the buttons).
 */
public record KitchenShiftTenure(String cityId, String login, LocalDateTime fromInclusive, LocalDateTime toExclusive) {

    public static final String ROLE_KITCHEN = "KITCHEN";

    /**
     * Builds kitchen tenures from shift membership rows.
     * End bound is {@code removedAt}, else {@code shift.endedAt}, else {@code null} (still active).
     */
    public static List<KitchenShiftTenure> fromShifts(List<ShopVenueShift> shifts) {
        if (CollectionUtils.isEmpty(shifts)) {
            return List.of();
        }
        List<KitchenShiftTenure> tenures = new ArrayList<>();
        for (ShopVenueShift shift : shifts) {
            if (shift == null || CollectionUtils.isEmpty(shift.getMembers()) || StringUtils.isBlank(shift.getCityId())) {
                continue;
            }
            for (ShopVenueShiftMember m : shift.getMembers()) {
                if (m == null
                        || StringUtils.isBlank(m.getLogin())
                        || !ROLE_KITCHEN.equals(m.getRole())
                        || m.getAddedAt() == null) {
                    continue;
                }
                LocalDateTime end = m.getRemovedAt() != null ? m.getRemovedAt() : shift.getEndedAt();
                tenures.add(new KitchenShiftTenure(shift.getCityId(), m.getLogin(), m.getAddedAt(), end));
            }
        }
        return tenures;
    }

    /** Tenures for a single login (role {@code KITCHEN} only). */
    public static List<KitchenShiftTenure> forLogin(List<ShopVenueShift> shifts, String login) {
        if (StringUtils.isBlank(login)) {
            return List.of();
        }
        return fromShifts(shifts).stream().filter(t -> login.equals(t.login())).toList();
    }

    /** {@code true} when {@code at} falls in {@code [fromInclusive, toExclusive)} at the same city. */
    public boolean contains(String cityId, LocalDateTime at) {
        if (at == null || StringUtils.isBlank(cityId) || !ShopCityAliases.sameCity(this.cityId, cityId)) {
            return false;
        }
        if (at.isBefore(fromInclusive)) {
            return false;
        }
        return toExclusive == null || at.isBefore(toExclusive);
    }

    /** Any tenure covers {@code (cityId, at)}. */
    public static boolean wasOnKitchenAt(List<KitchenShiftTenure> tenures, String cityId, LocalDateTime at) {
        if (CollectionUtils.isEmpty(tenures) || at == null || StringUtils.isBlank(cityId)) {
            return false;
        }
        for (KitchenShiftTenure t : tenures) {
            if (t.contains(cityId, at)) {
                return true;
            }
        }
        return false;
    }

    /** Logins of every kitchen tenure covering {@code (cityId, at)}. */
    public static List<String> kitchenLoginsAt(List<KitchenShiftTenure> tenures, String cityId, LocalDateTime at) {
        if (CollectionUtils.isEmpty(tenures) || at == null || StringUtils.isBlank(cityId)) {
            return List.of();
        }
        List<String> logins = new ArrayList<>();
        for (KitchenShiftTenure t : tenures) {
            if (t.contains(cityId, at) && !logins.contains(t.login())) {
                logins.add(t.login());
            }
        }
        return logins;
    }
}
