package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.DeliveryAddressDTO;
import com.panasiuk.pidkati.dto.shop.UpdateVenueOrderFulfillmentRequestDTO;
import com.panasiuk.pidkati.dto.shop.VenuePatchShopOrderDTO;
import com.panasiuk.pidkati.dto.shop.ShopOrderDTO;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderTotals;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import com.panasiuk.pidkati.model.shop.ShopPaymentStatus;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShopOrderServiceVenueFulfillmentTest {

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
    void pickupFromUnpaidDelivery_zeroesFeeWithoutStripe() throws Exception {
        ShopOrder order = unpaidDeliveryOrder();
        when(shopStaffCityService.requireStaffCityId("staff")).thenReturn("cz_praha");
        when(shopOrderRepository.findById("o1")).thenReturn(Optional.of(order));
        when(shopOrderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubSchedule(ShopFulfillmentChannel.PICKUP, 0L);
        when(shopPromoCodeService.recomputeDiscountCents(nullable(String.class), anyLong(), anyLong(), anyLong())).thenReturn(0L);

        UpdateVenueOrderFulfillmentRequestDTO body = pickupBody();
        service.updateVenueOrderFulfillment("o1", body, "staff");

        verify(shopStripeRefundService, never()).refundPaymentIntent(any(), anyLong(), any(), any());
        ArgumentCaptor<ShopOrder> captor = ArgumentCaptor.forClass(ShopOrder.class);
        verify(shopOrderRepository).save(captor.capture());
        assertThat(captor.getValue().getFulfillmentChannel()).isEqualTo(ShopFulfillmentChannel.PICKUP);
        assertThat(captor.getValue().getTotals().getDeliveryFeeCents()).isZero();
        assertThat(captor.getValue().getTotals().getTotalCents()).isEqualTo(500L);
        assertThat(captor.getValue().getAssignedCourierLogin()).isNull();
    }

    @Test
    void paidCardDeliveryToPickup_keepsStripeCapture_exposesCashCredit() throws Exception {
        ShopOrder order = paidCardDeliveryOrder();
        when(shopStaffCityService.requireStaffCityId("staff")).thenReturn("cz_praha");
        when(shopOrderRepository.findById("o1")).thenReturn(Optional.of(order));
        when(shopOrderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubSchedule(ShopFulfillmentChannel.PICKUP, 0L);
        when(shopPromoCodeService.recomputeDiscountCents(nullable(String.class), anyLong(), anyLong(), anyLong())).thenReturn(0L);

        ShopOrderDTO dto = service.updateVenueOrderFulfillment("o1", pickupBody(), "staff");

        verify(shopStripeRefundService, never()).refundPaymentIntent(any(), anyLong(), any(), any());
        ArgumentCaptor<ShopOrder> captor = ArgumentCaptor.forClass(ShopOrder.class);
        verify(shopOrderRepository).save(captor.capture());
        assertThat(captor.getValue().getPaidAmountCents()).isEqualTo(600L);
        assertThat(captor.getValue().getCashRefundedToCustomerCents()).isZero();
        assertThat(captor.getValue().getTotals().getTotalCents()).isEqualTo(500L);
        assertThat(dto.getCashCreditDueCents()).isEqualTo(100L);
    }

    @Test
    void paidCardPickupThenSameDelivery_clearsCashCredit() throws Exception {
        ShopOrder order = paidCardDeliveryOrder();
        order.setFulfillmentChannel(ShopFulfillmentChannel.PICKUP);
        order.setTotals(new ShopOrderTotals().setSubtotalCents(500).setDeliveryFeeCents(0).setTotalCents(500));
        when(shopStaffCityService.requireStaffCityId("staff")).thenReturn("cz_praha");
        when(shopOrderRepository.findById("o1")).thenReturn(Optional.of(order));
        when(shopOrderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubSchedule(ShopFulfillmentChannel.DELIVERY, 100L);
        when(shopPromoCodeService.recomputeDiscountCents(nullable(String.class), anyLong(), anyLong(), anyLong())).thenReturn(0L);

        ShopOrderDTO dto = service.updateVenueOrderFulfillment("o1", deliveryBody(100L), "staff");

        verify(shopStripeRefundService, never()).refundPaymentIntent(any(), anyLong(), any(), any());
        assertThat(dto.getTotals().getTotalCents()).isEqualTo(600L);
        assertThat(dto.getCashCreditDueCents()).isZero();
        assertThat(dto.isSurchargeDueAtDelivery()).isFalse();
    }

    @Test
    void confirmingCashCredit_persistsReturnedAmount() {
        ShopOrder order = paidCardDeliveryOrder();
        order.setFulfillmentChannel(ShopFulfillmentChannel.PICKUP);
        order.setTotals(new ShopOrderTotals().setSubtotalCents(500).setDeliveryFeeCents(0).setTotalCents(500));
        when(shopStaffCityService.requireStaffCityId("staff")).thenReturn("cz_praha");
        when(shopOrderRepository.findById("o1")).thenReturn(Optional.of(order));
        when(shopOrderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VenuePatchShopOrderDTO body = new VenuePatchShopOrderDTO();
        body.setCashCreditReturned(true);
        ShopOrderDTO dto = service.patchVenueOrder("o1", body, "staff");

        assertThat(dto.getCashRefundedToCustomerCents()).isEqualTo(100L);
        assertThat(dto.getCashCreditDueCents()).isZero();
    }

    @Test
    void rejectsWhenOutForDelivery() {
        ShopOrder order = unpaidDeliveryOrder();
        order.setFulfillmentStatus(ShopFulfillmentStatus.OUT_FOR_DELIVERY);
        when(shopStaffCityService.requireStaffCityId("staff")).thenReturn("cz_praha");
        when(shopOrderRepository.findById("o1")).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.updateVenueOrderFulfillment("o1", pickupBody(), "staff"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NEW, PREPARING, or READY_FOR_PICKUP");
    }

    private void stubSchedule(ShopFulfillmentChannel channel, long fee) {
        when(shopFulfillmentScheduleService.resolveChannel(any())).thenReturn(channel);
        when(shopFulfillmentScheduleService.normalizeDeliveryFeeCents(eq(channel), any())).thenReturn(fee);
    }

    private static UpdateVenueOrderFulfillmentRequestDTO pickupBody() {
        UpdateVenueOrderFulfillmentRequestDTO body = new UpdateVenueOrderFulfillmentRequestDTO();
        body.setFulfillmentChannel(ShopFulfillmentChannel.PICKUP);
        body.setAsap(true);
        body.setDeliveryFeeCents(0L);
        DeliveryAddressDTO address = new DeliveryAddressDTO();
        address.setLine1("Kamenická 1");
        address.setCity("Praha");
        address.setPostalCode("17000");
        address.setCountry("CZ");
        body.setDeliveryAddress(address);
        return body;
    }

    private static UpdateVenueOrderFulfillmentRequestDTO deliveryBody(long feeCents) {
        UpdateVenueOrderFulfillmentRequestDTO body = pickupBody();
        body.setFulfillmentChannel(ShopFulfillmentChannel.DELIVERY);
        body.setDeliveryFeeCents(feeCents);
        return body;
    }

    private static ShopOrder unpaidDeliveryOrder() {
        return new ShopOrder()
                .setId("o1")
                .setCityId("cz_praha")
                .setFulfillmentStatus(ShopFulfillmentStatus.NEW)
                .setFulfillmentChannel(ShopFulfillmentChannel.DELIVERY)
                .setPaymentMethod(ShopPaymentMethod.CASH_ON_DELIVERY)
                .setPaymentStatus(ShopPaymentStatus.UNPAID)
                .setAssignedCourierLogin("courier1")
                .setTotals(new ShopOrderTotals().setSubtotalCents(500).setDeliveryFeeCents(100).setTotalCents(600));
    }

    private static ShopOrder paidCardDeliveryOrder() {
        return unpaidDeliveryOrder()
                .setPaymentMethod(ShopPaymentMethod.CARD)
                .setPaymentStatus(ShopPaymentStatus.PAID)
                .setPaidAmountCents(600)
                .setStripePaymentIntentId("pi_1")
                .setAssignedCourierLogin(null);
    }
}
