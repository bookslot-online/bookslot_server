package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.shop.BookingProperties;
import com.panasiuk.pidkati.dto.shop.BookingCheckoutResponseDTO;
import com.panasiuk.pidkati.dto.shop.CreateShopOrderLineDTO;
import com.panasiuk.pidkati.dto.shop.CreateShopOrderRequestDTO;
import com.panasiuk.pidkati.dto.shop.DeliveryAddressDTO;
import com.panasiuk.pidkati.model.shop.BookingStatus;
import com.panasiuk.pidkati.dto.shop.AppliedPromoCodeDTO;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderLineItem;
import com.panasiuk.pidkati.model.shop.ShopOrderTotals;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import com.panasiuk.pidkati.model.shop.ShopPromoDiscountType;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final String LOGIN = "user@example.com";
    private static final String IDEMPOTENCY_KEY = "idem-1";

    @Mock private ShopOrderRepository shopOrderRepository;
    @Mock private ShopOrderLineBuilder shopOrderLineBuilder;
    @Mock private ShopCheckoutStripeService shopCheckoutStripeService;
    @Mock private ShopOrderService shopOrderService;
    @Mock private UserRepository userRepository;
    @Mock private BookingCache bookingCache;
    @Mock private BookingIdempotencyService idempotencyService;
    @Mock private ShopPromoCodeService shopPromoCodeService;
    @Mock private ShopFulfillmentScheduleService shopFulfillmentScheduleService;
    @Mock private Session stripeSession;

    private BookingService bookingService;

    @BeforeEach
    void setUp() {
        BookingProperties props = new BookingProperties();
        bookingService = new BookingService(
                shopOrderRepository, shopOrderLineBuilder, shopCheckoutStripeService, shopOrderService,
                userRepository, bookingCache, idempotencyService, props, shopPromoCodeService,
                shopFulfillmentScheduleService);
        lenient().when(shopFulfillmentScheduleService.resolveChannel(any()))
                .thenReturn(ShopFulfillmentChannel.DELIVERY);
        lenient().when(shopFulfillmentScheduleService.normalizeDeliveryFeeCents(any(), any()))
                .thenAnswer(inv -> {
                    Long fee = inv.getArgument(1);
                    return fee != null ? fee : 0L;
                });
    }

    @Test
    void checkout_reusesActivePendingBookingWhenOneExists() throws Exception {
        stubUser();
        stubLineBuilder(1500L);
        ShopOrder active = matchingPendingBooking("b-1", LocalDateTime.now().plusMinutes(20), 1500L, null);
        when(shopOrderRepository.findFirstByCustomerUserLoginAndBookingStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                eq(LOGIN), eq(BookingStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(Optional.of(active));
        when(stripeSession.getId()).thenReturn("cs_refreshed");
        when(stripeSession.getUrl()).thenReturn("https://stripe.test/checkout/cs_refreshed");
        when(shopCheckoutStripeService.createBookingPaymentSession(anyString(), eq(1500L), anyString(), any(), any()))
                .thenReturn(stripeSession);
        when(shopOrderRepository.save(any(ShopOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingCheckoutResponseDTO response = bookingService.checkout(cardRequest(), LOGIN, null);

        assertThat(response.getBookingId()).isEqualTo("b-1");
        assertThat(response.getStripeCheckoutUrl()).isEqualTo("https://stripe.test/checkout/cs_refreshed");
        verify(shopCheckoutStripeService).createBookingPaymentSession(anyString(), eq(1500L), anyString(), any(), any());
        verify(shopOrderRepository).save(any(ShopOrder.class));
    }

    @Test
    void checkout_recreatesBookingWhenPromoCodeChanges() throws Exception {
        stubUser();
        stubLineBuilder(1500L);
        ShopOrder active = matchingPendingBooking("b-1", LocalDateTime.now().plusMinutes(20), 1500L, null);
        when(shopOrderRepository.findFirstByCustomerUserLoginAndBookingStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                eq(LOGIN), eq(BookingStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(Optional.of(active));
        when(shopOrderRepository.findById("b-1")).thenReturn(Optional.of(active));
        when(shopOrderRepository.save(any(ShopOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stripeSession.getId()).thenReturn("cs_test_promo");
        when(stripeSession.getUrl()).thenReturn("https://stripe.test/checkout/cs_test_promo");
        when(shopCheckoutStripeService.createBookingPaymentSession(anyString(), eq(1190L), anyString(), any(), any()))
                .thenReturn(stripeSession);
        when(shopPromoCodeService.apply(anyString(), anyString(), any(), anyString(), anyString(), anyString(), anyLong(), anyLong()))
                .thenReturn(new AppliedPromoCodeDTO()
                        .setPromoCodeId("promo-1")
                        .setCode("SUMMER300")
                        .setDiscountType(ShopPromoDiscountType.FIXED_CENTS)
                        .setDiscountCents(310L));

        CreateShopOrderRequestDTO request = cardRequest();
        request.setPromoCode("SUMMER300");
        request.setDeliveryFeeCents(0L);

        BookingCheckoutResponseDTO response = bookingService.checkout(request, LOGIN, null);

        assertThat(response.getStripeCheckoutUrl()).isEqualTo("https://stripe.test/checkout/cs_test_promo");
        verify(shopPromoCodeService).releaseForOrder("b-1");
        verify(shopCheckoutStripeService).createBookingPaymentSession(anyString(), eq(1190L), anyString(), any(), any());
    }

    @Test
    void checkout_createsNewBookingWithExpiresAtAndTotalsWhenNoneActive() throws Exception {
        stubUser();
        when(shopOrderRepository.findFirstByCustomerUserLoginAndBookingStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                anyString(), any(), any())).thenReturn(Optional.empty());
        stubLineBuilder(1500L);
        when(stripeSession.getId()).thenReturn("cs_test_1");
        when(stripeSession.getUrl()).thenReturn("https://stripe.test/checkout/cs_test_1");
        when(shopCheckoutStripeService.createBookingPaymentSession(anyString(), eq(1500L), anyString(), any(), any()))
                .thenReturn(stripeSession);
        when(shopOrderRepository.save(any(ShopOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingCheckoutResponseDTO response = bookingService.checkout(cardRequest(), LOGIN, null);

        assertThat(response.getStripeCheckoutUrl()).isEqualTo("https://stripe.test/checkout/cs_test_1");
        ArgumentCaptor<ShopOrder> captor = ArgumentCaptor.forClass(ShopOrder.class);
        verify(shopOrderRepository, times(2)).save(captor.capture());
        ShopOrder saved = captor.getAllValues().get(0);
        assertThat(saved.getBookingStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(saved.isDraft()).isTrue();
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.getExpiresAt()).isAfter(LocalDateTime.now().plusMinutes(29));
        assertThat(saved.getTotals().getTotalCents()).isEqualTo(1500L);
        assertThat(saved.getStripeCheckoutSessionId()).isEqualTo("cs_test_1");
        verify(bookingCache).cacheBooking(any(ShopOrder.class), any());
        verify(bookingCache).cacheActiveBooking(eq(LOGIN), anyString(), any());
    }

    @Test
    void checkout_idempotencyKeyReturnsExistingBookingWithoutCreatingNew() throws Exception {
        stubUser();
        ShopOrder existing = pendingBooking("b-existing", LocalDateTime.now().plusMinutes(15));
        when(idempotencyService.findBookingIdByKey(IDEMPOTENCY_KEY)).thenReturn(Optional.of("b-existing"));
        when(bookingCache.findBookingById("b-existing")).thenReturn(Optional.of(existing));

        BookingCheckoutResponseDTO response = bookingService.checkout(cardRequest(), LOGIN, IDEMPOTENCY_KEY);

        assertThat(response.getBookingId()).isEqualTo("b-existing");
        verify(shopOrderRepository, never()).save(any(ShopOrder.class));
        verify(shopCheckoutStripeService, never()).createBookingPaymentSession(anyString(), anyLong(), anyString(), any(), any());
    }

    @Test
    void checkout_duplicateKeyRaceReturnsExistingActiveBooking() throws Exception {
        stubUser();
        when(shopOrderRepository.findFirstByCustomerUserLoginAndBookingStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                anyString(), any(), any()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(pendingBooking("b-winner", LocalDateTime.now().plusMinutes(20))));
        stubLineBuilder(2000L);
        when(shopOrderRepository.save(any(ShopOrder.class)))
                .thenThrow(new DuplicateKeyException("unique index violation"))
                .thenReturn(null);

        BookingCheckoutResponseDTO response = bookingService.checkout(cardRequest(), LOGIN, null);

        assertThat(response.getBookingId()).isEqualTo("b-winner");
    }

    @Test
    void checkout_rejectsCashOnDelivery() {
        assertThatThrownBy(() -> bookingService.checkout(codRequest(), LOGIN, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void markExpired_flipsPendingToExpiredAndEvictsCaches() {
        ShopOrder booking = pendingBooking("b-2", LocalDateTime.now().minusMinutes(1));
        when(shopOrderRepository.findById("b-2")).thenReturn(Optional.of(booking));
        when(shopOrderRepository.save(any(ShopOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.markExpired("b-2");

        assertThat(booking.getBookingStatus()).isEqualTo(BookingStatus.EXPIRED);
        verify(shopPromoCodeService).releaseForOrder("b-2");
        verify(bookingCache).evictBooking("b-2");
        verify(bookingCache).evictActive(LOGIN);
    }

    @Test
    void markExpired_leavesPaidBookingUntouched() {
        ShopOrder paid = pendingBooking("b-3", LocalDateTime.now().plusMinutes(10));
        paid.setBookingStatus(BookingStatus.PAID);
        when(shopOrderRepository.findById("b-3")).thenReturn(Optional.of(paid));

        bookingService.markExpired("b-3");

        assertThat(paid.getBookingStatus()).isEqualTo(BookingStatus.PAID);
        verify(shopOrderRepository, never()).save(any(ShopOrder.class));
        verify(bookingCache, never()).evictBooking(anyString());
    }

    private void stubUser() {
        User user = new User().setLogin(LOGIN).setPhone("+420123456789").setEmail(LOGIN);
        when(userRepository.findById(LOGIN)).thenReturn(Optional.of(user));
    }

    private void stubLineBuilder(long subtotal) {
        when(shopOrderLineBuilder.build(anyString(), any()))
                .thenReturn(new ShopOrderLineBuilder.BuiltLines(List.of(), subtotal, Map.of()));
    }

    private ShopOrder pendingBooking(String id, LocalDateTime expiresAt) {
        return matchingPendingBooking(id, expiresAt, 1500L, null);
    }

    private ShopOrder matchingPendingBooking(String id, LocalDateTime expiresAt, long subtotalCents, String promoCode) {
        ShopOrderTotals totals = new ShopOrderTotals()
                .setSubtotalCents(subtotalCents)
                .setDeliveryFeeCents(0L)
                .setTotalCents(subtotalCents)
                .setPromoCode(promoCode);
        return new ShopOrder()
                .setId(id)
                .setCityId("cz_praha")
                .setCustomerUserLogin(LOGIN)
                .setBookingStatus(BookingStatus.PENDING)
                .setExpiresAt(expiresAt)
                .setPaymentMethod(ShopPaymentMethod.CARD)
                .setStripeCheckoutUrl("https://stripe.test/checkout/" + id)
                .setTotals(totals)
                .setItems(List.of(new ShopOrderLineItem().setProductId("p-1").setQuantity(1)));
    }

    private CreateShopOrderRequestDTO cardRequest() {
        return baseRequest(ShopPaymentMethod.CARD);
    }

    private CreateShopOrderRequestDTO codRequest() {
        return baseRequest(ShopPaymentMethod.CASH_ON_DELIVERY);
    }

    private CreateShopOrderRequestDTO baseRequest(ShopPaymentMethod method) {
        CreateShopOrderRequestDTO req = new CreateShopOrderRequestDTO();
        req.setCityId("praha");
        req.setPaymentMethod(method);
        req.setDeliveryFeeCents(0L);
        req.setDeliveryAddress(new DeliveryAddressDTO());
        CreateShopOrderLineDTO line = new CreateShopOrderLineDTO();
        line.setProductId("p-1");
        line.setQuantity(1);
        req.setLines(List.of(line));
        return req;
    }
}
