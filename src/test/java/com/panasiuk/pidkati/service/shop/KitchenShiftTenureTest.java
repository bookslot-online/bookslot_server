package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopVenueShift;
import com.panasiuk.pidkati.model.shop.ShopVenueShiftMember;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KitchenShiftTenureTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 8, 2, 19, 0, 0);

    @Test
    void contains_inclusiveStartExclusiveEnd() {
        KitchenShiftTenure tenure = new KitchenShiftTenure("cz_praha", "cook_yulia", T0.plusMinutes(27).plusSeconds(56), null);

        assertThat(tenure.contains("cz_praha", T0.plusMinutes(27).plusSeconds(56))).isTrue();
        assertThat(tenure.contains("cz_praha", T0.plusMinutes(28).plusSeconds(14))).isTrue();
        assertThat(tenure.contains("cz_praha", T0.plusMinutes(27).plusSeconds(13))).isFalse();
        assertThat(tenure.contains("praha", T0.plusMinutes(28))).isTrue();
    }

    @Test
    void contains_respectsRemovedAt() {
        LocalDateTime added = T0.plusMinutes(10);
        LocalDateTime removed = T0.plusMinutes(40);
        KitchenShiftTenure tenure = new KitchenShiftTenure("cz_praha", "cook_yulia", added, removed);

        assertThat(tenure.contains("cz_praha", T0.plusMinutes(39).plusSeconds(59))).isTrue();
        assertThat(tenure.contains("cz_praha", removed)).isFalse();
    }

    @Test
    void fromShifts_buildsKitchenTenuresOnly() {
        ShopVenueShift shift = new ShopVenueShift()
                .setCityId("cz_praha")
                .setStartedAt(T0)
                .setEndedAt(T0.plusHours(4));
        shift.getMembers().add(new ShopVenueShiftMember()
                .setLogin("cook_yulia")
                .setRole("KITCHEN")
                .setAddedAt(T0.plusMinutes(27).plusSeconds(56)));
        shift.getMembers().add(new ShopVenueShiftMember()
                .setLogin("cashier")
                .setRole("VENUE")
                .setAddedAt(T0));
        shift.getMembers().add(new ShopVenueShiftMember()
                .setLogin("cook_ivan")
                .setRole("KITCHEN")
                .setAddedAt(T0)
                .setRemovedAt(T0.plusMinutes(20)));

        List<KitchenShiftTenure> tenures = KitchenShiftTenure.fromShifts(List.of(shift));

        assertThat(tenures).hasSize(2);
        assertThat(KitchenShiftTenure.forLogin(List.of(shift), "cook_yulia")).hasSize(1);
        assertThat(KitchenShiftTenure.kitchenLoginsAt(
                tenures, "cz_praha", T0.plusMinutes(28))).containsExactly("cook_yulia");
        assertThat(KitchenShiftTenure.kitchenLoginsAt(
                tenures, "cz_praha", T0.plusMinutes(10))).containsExactly("cook_ivan");
    }

    @Test
    void yuliaCase_prepBeforeJoin_readyAfterJoin() {
        LocalDateTime joined = LocalDateTime.of(2026, 8, 2, 19, 27, 56);
        LocalDateTime prep = LocalDateTime.of(2026, 8, 2, 19, 27, 13);
        LocalDateTime ready = LocalDateTime.of(2026, 8, 2, 19, 28, 14);
        List<KitchenShiftTenure> tenures = List.of(
                new KitchenShiftTenure("cz_praha", "cook_yulia", joined, null));

        assertThat(KitchenShiftTenure.wasOnKitchenAt(tenures, "cz_praha", prep)).isFalse();
        assertThat(KitchenShiftTenure.wasOnKitchenAt(tenures, "cz_praha", ready)).isTrue();
    }
}
