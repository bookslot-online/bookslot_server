package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.ShopVenueCourierDTO;
import com.panasiuk.pidkati.model.shop.ShopVenueShift;
import com.panasiuk.pidkati.model.shop.ShopVenueShiftMember;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.shop.ShopOrderWorkflowEventRepository;
import com.panasiuk.pidkati.repository.shop.ShopProductRepository;
import com.panasiuk.pidkati.repository.shop.ShopVenueShiftRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.users.UserDeliveryAddressBookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShopOrderServiceVenueCouriersTest {

    @Mock private ShopOrderRepository shopOrderRepository;
    @Mock private ShopProductRepository shopProductRepository;
    @Mock private UserRepository userRepository;
    @Mock private ShopCheckoutStripeService shopCheckoutStripeService;
    @Mock private ShopOrderStateService shopOrderStateService;
    @Mock private ShopStaffCityService shopStaffCityService;
    @Mock private UserDeliveryAddressBookService userDeliveryAddressBookService;
    @Mock private ShopIikoSyncService shopIikoSyncService;
    @Mock private ShopOrderWorkflowRecorder shopOrderWorkflowRecorder;
    @Mock private ShopOrderWorkflowEventRepository shopOrderWorkflowEventRepository;
    @Mock private PhoneNumberNormalizer phoneNumberNormalizer;
    @Mock private ShopOrderLineBuilder shopOrderLineBuilder;
    @Mock private ShopPromoCodeService shopPromoCodeService;
    @Mock private VenueCustomerService venueCustomerService;
    @Mock private VenueCustomerOrderEligibilityService venueCustomerOrderEligibilityService;
    @Mock private PhoneOrderInviteService phoneOrderInviteService;
    @Mock private ShopFulfillmentScheduleService shopFulfillmentScheduleService;
    @Mock private ShopStripeRefundService shopStripeRefundService;
    @Mock private ShopVenueShiftRepository shopVenueShiftRepository;

    private ShopOrderService service;

    @BeforeEach
    void setUp() {
        service = new ShopOrderService(
                shopOrderRepository,
                shopProductRepository,
                userRepository,
                shopCheckoutStripeService,
                shopOrderStateService,
                shopStaffCityService,
                userDeliveryAddressBookService,
                shopIikoSyncService,
                shopOrderWorkflowRecorder,
                shopOrderWorkflowEventRepository,
                phoneNumberNormalizer,
                shopOrderLineBuilder,
                shopPromoCodeService,
                venueCustomerService,
                venueCustomerOrderEligibilityService,
                phoneOrderInviteService,
                shopFulfillmentScheduleService,
                shopStripeRefundService,
                shopVenueShiftRepository);
    }

    @Test
    void listVenueCouriers_includesActiveShiftCourierWithoutCourierAccountRole() {
        when(shopStaffCityService.requireStaffCityId("staff")).thenReturn("cz_praha");
        when(userRepository.findActiveCouriersForShopCities(List.of(
                        "cz_praha", "cz_praha_holesovice", "cz_praha_vrsovice", "praha", "cz_prague", "prague")))
                .thenReturn(List.of(courierUser("courier_marta", "Marta", "Novakova")));
        when(shopVenueShiftRepository.findFirstByCityIdAndEndedAtIsNull("cz_praha"))
                .thenReturn(Optional.of(activeShiftWithCourier("denysPanasiuk")));
        when(userRepository.findById("denysPanasiuk"))
                .thenReturn(Optional.of(venueUser("denysPanasiuk", "Denys", "Panasiuk")));

        List<ShopVenueCourierDTO> couriers = service.listVenueCouriers("staff");

        assertThat(couriers).extracting(ShopVenueCourierDTO::getLogin)
                .containsExactlyInAnyOrder("courier_marta", "denysPanasiuk");
    }

    private static User courierUser(String login, String firstName, String lastName) {
        return new User()
                .setLogin(login)
                .setActive(true)
                .setRoles(List.of("USER", "COURIER"))
                .setFirstName(firstName)
                .setLastName(lastName)
                .setParameters(Map.of("shopCityId", "cz_praha"));
    }

    private static User venueUser(String login, String firstName, String lastName) {
        return new User()
                .setLogin(login)
                .setActive(true)
                .setRoles(List.of("USER", "VENUE"))
                .setFirstName(firstName)
                .setLastName(lastName)
                .setParameters(Map.of("shopCityId", "cz_praha"));
    }

    private static ShopVenueShift activeShiftWithCourier(String courierLogin) {
        return new ShopVenueShift()
                .setCityId("cz_praha")
                .setMembers(List.of(new ShopVenueShiftMember()
                        .setLogin(courierLogin)
                        .setRole("COURIER")
                        .setAddedAt(LocalDateTime.now())));
    }
}
