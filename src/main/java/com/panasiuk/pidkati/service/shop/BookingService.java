package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.shop.BookingProperties;
import com.panasiuk.pidkati.dto.shop.AppliedPromoCodeDTO;
import com.panasiuk.pidkati.dto.shop.BookingCheckoutResponseDTO;
import com.panasiuk.pidkati.dto.shop.CreateShopOrderLineDTO;
import com.panasiuk.pidkati.dto.shop.CreateShopOrderRequestDTO;
import com.panasiuk.pidkati.dto.shop.CreateShopOrderSelectedOptionDTO;
import com.panasiuk.pidkati.model.shop.BookingStatus;
import com.panasiuk.pidkati.model.shop.ShopDeliveryAddressSnapshot;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderLineItem;
import com.panasiuk.pidkati.model.shop.ShopOrderSelectedOptionSnapshot;
import com.panasiuk.pidkati.model.shop.ShopOrderTotals;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import com.panasiuk.pidkati.model.shop.ShopPaymentStatus;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.users.UserDeliveryAddressBookService;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Orchestrates the booking (pending order) lifecycle: get-or-create an active PENDING booking per user,
 * reuse it on repeated checkout, create a fresh Stripe Checkout Session, and write-through Redis.
 *
 * <p>Strategy for cart changes after checkout: <b>expire + new</b> — there is no live PATCH of a booking's
 * items. A stale PENDING booking is flipped to EXPIRED by the expiry sweeper (or naturally ages out), and the
 * next "Оформити" creates a brand-new booking. This avoids mutating an immutable Stripe Checkout Session and
 * keeps the flow race-free.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BookingService {

    private final ShopOrderRepository shopOrderRepository;
    private final ShopOrderLineBuilder shopOrderLineBuilder;
    private final ShopCheckoutStripeService shopCheckoutStripeService;
    private final ShopOrderService shopOrderService;
    private final UserRepository userRepository;
    private final BookingCache bookingCache;
    private final BookingIdempotencyService idempotencyService;
    private final BookingProperties bookingProperties;
    private final ShopPromoCodeService shopPromoCodeService;
    private final ShopFulfillmentScheduleService shopFulfillmentScheduleService;

    public BookingCheckoutResponseDTO checkout(CreateShopOrderRequestDTO request, String login, String idempotencyKey) {
        assertCardOnly(request);
        User user = requireUserWithPhone(login);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<String> cached = idempotencyService.findBookingIdByKey(idempotencyKey);
            if (cached.isPresent()) {
                return responseForExisting(cached.get());
            }
        }

        Optional<ShopOrder> active = findActivePendingBooking(login);
        if (active.isPresent()) {
            ShopOrder existing = active.get();
            if (bookingMatchesRequest(existing, request)) {
                return toResponse(refreshStripeSession(existing, user, request));
            }
            markExpired(existing.getId());
        }

        try {
            return toResponse(createPendingBooking(request, login, user, idempotencyKey));
        } catch (DuplicateKeyException race) {
            return findActivePendingBooking(login)
                    .map(this::toResponse)
                    .orElseThrow(() -> race);
        }
    }

    @Transactional
    public void markPaid(String bookingId, String checkoutSessionId, String paymentIntentId) {
        shopOrderService.markPaidFromStripe(bookingId, checkoutSessionId, paymentIntentId);
        invalidateCaches(bookingId);
    }

    @Transactional
    public void markExpired(String bookingId) {
        ShopOrder order = shopOrderRepository.findById(bookingId).orElse(null);
        if (order == null || order.getBookingStatus() != BookingStatus.PENDING) {
            return;
        }
        order.setBookingStatus(BookingStatus.EXPIRED);
        shopOrderRepository.save(order);
        shopPromoCodeService.releaseForOrder(bookingId);
        invalidateCaches(bookingId);
        log.info("Booking {} marked EXPIRED", bookingId);
    }

    private BookingCheckoutResponseDTO responseForExisting(String bookingId) {
        ShopOrder cached = bookingCache.findBookingById(bookingId).orElse(null);
        if (cached != null) {
            return toResponse(cached);
        }
        return shopOrderRepository.findById(bookingId)
                .map(this::toResponse)
                .orElseThrow(() -> new IllegalStateException("Idempotency key points to missing booking " + bookingId));
    }

    private ShopOrder createPendingBooking(CreateShopOrderRequestDTO request, String login, User user, String idempotencyKey) {
        String cityId = ShopCityAliases.normalize(request.getCityId());
        ShopFulfillmentChannel channel = shopFulfillmentScheduleService.resolveChannel(request.getFulfillmentChannel());
        shopFulfillmentScheduleService.assertDeliveryAddress(channel, request.getDeliveryAddress());
        shopFulfillmentScheduleService.validateDesiredReadyAt(cityId, channel, request.getDesiredReadyAt());
        ShopOrderLineBuilder.BuiltLines built =
                shopOrderLineBuilder.build(cityId, request.getLines(), request.getCheckoutLocale(), channel);
        long deliveryFee = shopFulfillmentScheduleService.normalizeDeliveryFeeCents(channel, request.getDeliveryFeeCents());
        long subtotal = built.subtotalCents();
        String bookingId = UUID.randomUUID().toString();
        ShopOrderTotals totals = new ShopOrderTotals()
                .setSubtotalCents(subtotal)
                .setDeliveryFeeCents(deliveryFee)
                .setTotalCents(subtotal + deliveryFee);
        String promoCode = request.getPromoCode();
        if (promoCode != null && !promoCode.isBlank()) {
            AppliedPromoCodeDTO applied = shopPromoCodeService.apply(
                    promoCode, cityId, request.getBranchId(), bookingId, login, login, subtotal, deliveryFee);
            totals.setDiscountCents(applied.getDiscountCents())
                    .setPromoCode(applied.getCode())
                    .setPromoCodeId(applied.getPromoCodeId())
                    .setTotalCents(subtotal + deliveryFee - applied.getDiscountCents());
        }
        long total = totals.getTotalCents();

        ShopDeliveryAddressSnapshot deliveryAddress = channel.isPickup()
                ? UserDeliveryAddressBookService.toSnapshotOrNull(request.getDeliveryAddress())
                : UserDeliveryAddressBookService.toSnapshotStatic(request.getDeliveryAddress());

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusMinutes(bookingProperties.getPendingTtlMinutes());

        ShopOrder order = new ShopOrder()
                .setId(bookingId)
                .setVersion(0L)
                .setCityId(cityId)
                .setBranchId(request.getBranchId())
                .setCustomerUserLogin(login)
                .setPaymentMethod(ShopPaymentMethod.CARD)
                .setPaymentStatus(ShopPaymentStatus.UNPAID)
                .setFulfillmentStatus(ShopFulfillmentStatus.NEW)
                .setDraft(true)
                .setBookingStatus(BookingStatus.PENDING)
                .setExpiresAt(expiresAt)
                .setItems(built.items())
                .setTotals(totals)
                .setDeliveryAddress(deliveryAddress)
                .setFulfillmentChannel(channel)
                .setDesiredReadyAt(request.getDesiredReadyAt())
                .setCustomerLocale(request.getCheckoutLocale())
                .setCreatedAt(now)
                .setUpdatedAt(now);
        order = shopOrderRepository.save(order);

        Session session = createStripeSession(bookingId, total, user, request);
        order.setStripeCheckoutSessionId(session.getId());
        order.setStripeCheckoutUrl(session.getUrl());
        shopOrderRepository.save(order);

        Duration ttl = Duration.between(now, expiresAt);
        bookingCache.cacheBooking(order, ttl);
        bookingCache.cacheActiveBooking(login, bookingId, ttl);
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            idempotencyService.storeIfAbsent(idempotencyKey, bookingId,
                    Duration.ofMinutes(bookingProperties.getIdempotencyTtlMinutes()));
        }
        return order;
    }

    private Session createStripeSession(String bookingId, long totalCents, User user, CreateShopOrderRequestDTO request) {
        try {
            return shopCheckoutStripeService.createBookingPaymentSession(
                    bookingId,
                    totalCents,
                    user.getEmail(),
                    ShopStripeCheckoutLocaleResolver.resolve(request.getCheckoutLocale(), request.getDeviceLocale()),
                    request.getReturnOrigin());
        } catch (StripeException e) {
            shopOrderRepository.deleteById(bookingId);
            bookingCache.evictBooking(bookingId);
            bookingCache.evictActive(user.getLogin());
            throw new IllegalStateException("Failed to start card payment: " + e.getMessage(), e);
        }
    }

    private ShopOrder refreshStripeSession(ShopOrder order, User user, CreateShopOrderRequestDTO request) {
        if (order.getTotals() == null) {
            return order;
        }
        try {
            Session session = shopCheckoutStripeService.createBookingPaymentSession(
                    order.getId(),
                    order.getTotals().getTotalCents(),
                    user.getEmail(),
                    ShopStripeCheckoutLocaleResolver.resolve(request.getCheckoutLocale(), request.getDeviceLocale()),
                    request.getReturnOrigin());
            order.setStripeCheckoutSessionId(session.getId());
            order.setStripeCheckoutUrl(session.getUrl());
            order.setUpdatedAt(LocalDateTime.now());
            order = shopOrderRepository.save(order);
            if (order.getExpiresAt() != null) {
                Duration ttl = Duration.between(LocalDateTime.now(), order.getExpiresAt());
                if (!ttl.isNegative() && !ttl.isZero()) {
                    bookingCache.cacheBooking(order, ttl);
                }
            }
            return order;
        } catch (StripeException e) {
            throw new IllegalStateException("Failed to start card payment: " + e.getMessage(), e);
        }
    }

    private Optional<ShopOrder> findActivePendingBooking(String login) {
        String cachedId = bookingCache.findActiveBookingId(login).orElse(null);
        if (cachedId != null) {
            Optional<ShopOrder> cached = bookingCache.findBookingById(cachedId);
            if (cached.isPresent() && isLivePending(cached.get())) {
                return cached;
            }
        }
        Optional<ShopOrder> fromDb = shopOrderRepository
                .findFirstByCustomerUserLoginAndBookingStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        login, BookingStatus.PENDING, LocalDateTime.now());
        fromDb.ifPresent(o -> {
            Duration ttl = Duration.between(LocalDateTime.now(), o.getExpiresAt());
            bookingCache.cacheBooking(o, ttl);
            bookingCache.cacheActiveBooking(login, o.getId(), ttl);
        });
        return fromDb;
    }

    private static boolean isLivePending(ShopOrder order) {
        return order.getBookingStatus() == BookingStatus.PENDING
                && order.getExpiresAt() != null
                && order.getExpiresAt().isAfter(LocalDateTime.now());
    }

    private void invalidateCaches(String bookingId) {
        bookingCache.evictBooking(bookingId);
        shopOrderRepository.findById(bookingId)
                .ifPresent(o -> bookingCache.evictActive(o.getCustomerUserLogin()));
    }

    private static void assertCardOnly(CreateShopOrderRequestDTO request) {
        if (request.getPaymentMethod() != ShopPaymentMethod.CARD) {
            throw new IllegalArgumentException("Only CARD payment is supported via the booking checkout endpoint");
        }
        if (request.getLines() == null || request.getLines().isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one line");
        }
    }

    private User requireUserWithPhone(String login) {
        User user = userRepository.findById(login)
                .orElseThrow(() -> new IllegalStateException("User not found"));
        if (user.getPhone() == null || user.getPhone().isBlank()) {
            throw new IllegalArgumentException("Phone number is required to place an order");
        }
        return user;
    }

    private BookingCheckoutResponseDTO toResponse(ShopOrder order) {
        return new BookingCheckoutResponseDTO()
                .setBookingId(order.getId())
                .setStripeCheckoutUrl(order.getStripeCheckoutUrl())
                .setPaymentMethod(order.getPaymentMethod());
    }

    /**
     * Whether an active PENDING booking still reflects the checkout the customer is submitting. When it
     * does not (cart edits, promo applied/removed, etc.) the booking must be expired and recreated so the
     * Stripe session amount stays in sync.
     */
    private boolean bookingMatchesRequest(ShopOrder order, CreateShopOrderRequestDTO request) {
        if (order.getTotals() == null || order.getItems() == null) {
            return false;
        }
        String requestCity = ShopCityAliases.normalize(request.getCityId());
        if (!ShopCityAliases.sameCity(order.getCityId(), requestCity)) {
            return false;
        }
        if (!Objects.equals(normalizeBranch(order.getBranchId()), normalizeBranch(request.getBranchId()))) {
            return false;
        }
        ShopFulfillmentChannel requestChannel = shopFulfillmentScheduleService.resolveChannel(request.getFulfillmentChannel());
        long deliveryFee = shopFulfillmentScheduleService.normalizeDeliveryFeeCents(
                requestChannel, request.getDeliveryFeeCents());
        if (order.getTotals().getDeliveryFeeCents() != deliveryFee) {
            return false;
        }
        if (ShopFulfillmentChannel.orDelivery(order.getFulfillmentChannel()) != requestChannel) {
            return false;
        }
        if (!Objects.equals(order.getDesiredReadyAt(), request.getDesiredReadyAt())) {
            return false;
        }
        if (!Objects.equals(normalizePromoCode(order.getTotals().getPromoCode()), normalizePromoCode(request.getPromoCode()))) {
            return false;
        }
        ShopOrderLineBuilder.BuiltLines built =
                shopOrderLineBuilder.build(requestCity, request.getLines(), null, requestChannel);
        if (built.subtotalCents() != order.getTotals().getSubtotalCents()) {
            return false;
        }
        return lineFingerprintsEqual(order.getItems(), request.getLines());
    }

    private static boolean lineFingerprintsEqual(List<ShopOrderLineItem> items, List<CreateShopOrderLineDTO> lines) {
        List<String> orderLines = items.stream().map(BookingService::lineFingerprint).sorted().toList();
        List<String> requestLines = lines.stream().map(BookingService::lineFingerprint).sorted().toList();
        return orderLines.equals(requestLines);
    }

    private static String lineFingerprint(ShopOrderLineItem item) {
        StringBuilder sb = new StringBuilder();
        sb.append(item.getProductId()).append('|').append(item.getQuantity());
        if (item.getSelectedOptions() != null && !item.getSelectedOptions().isEmpty()) {
            item.getSelectedOptions().stream()
                    .sorted(Comparator
                            .comparing(ShopOrderSelectedOptionSnapshot::getGroupId, Comparator.nullsFirst(String::compareTo))
                            .thenComparing(ShopOrderSelectedOptionSnapshot::getOptionId, Comparator.nullsFirst(String::compareTo))
                            .thenComparingInt(ShopOrderSelectedOptionSnapshot::getQuantity))
                    .forEach(opt -> sb.append('|')
                            .append(opt.getGroupId() != null ? opt.getGroupId() : "")
                            .append(':')
                            .append(opt.getOptionId())
                            .append(':')
                            .append(opt.getQuantity()));
        }
        return sb.toString();
    }

    private static String lineFingerprint(CreateShopOrderLineDTO line) {
        StringBuilder sb = new StringBuilder();
        sb.append(line.getProductId()).append('|').append(line.getQuantity());
        if (line.getSelectedOptions() != null && !line.getSelectedOptions().isEmpty()) {
            line.getSelectedOptions().stream()
                    .sorted(Comparator
                            .comparing(CreateShopOrderSelectedOptionDTO::getGroupId, Comparator.nullsFirst(String::compareTo))
                            .thenComparing(CreateShopOrderSelectedOptionDTO::getOptionProductId, Comparator.nullsFirst(String::compareTo))
                            .thenComparingInt(CreateShopOrderSelectedOptionDTO::getQuantity))
                    .forEach(opt -> sb.append('|')
                            .append(opt.getGroupId() != null ? opt.getGroupId() : "")
                            .append(':')
                            .append(opt.getOptionProductId())
                            .append(':')
                            .append(opt.getQuantity()));
        }
        return sb.toString();
    }

    private static String normalizePromoCode(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isBlank() ? null : trimmed.toUpperCase();
    }

    private static String normalizeBranch(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isBlank() ? null : trimmed;
    }
}
