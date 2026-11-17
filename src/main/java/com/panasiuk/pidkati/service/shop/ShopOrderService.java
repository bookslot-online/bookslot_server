package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.*;
import com.panasiuk.pidkati.model.shop.*;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopOrderRepository;
import com.panasiuk.pidkati.repository.shop.ShopOrderWorkflowEventRepository;
import com.panasiuk.pidkati.repository.shop.ShopProductRepository;
import com.panasiuk.pidkati.repository.shop.ShopVenueShiftRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.users.UserDeliveryAddressBookService;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ShopOrderService {

    private static final Logger log = LoggerFactory.getLogger(ShopOrderService.class);

    private final ShopOrderRepository shopOrderRepository;
    private final ShopProductRepository shopProductRepository;
    private final UserRepository userRepository;
    private final ShopCheckoutStripeService shopCheckoutStripeService;
    private final ShopOrderStateService shopOrderStateService;
    private final ShopStaffCityService shopStaffCityService;
    private final UserDeliveryAddressBookService userDeliveryAddressBookService;
    private final ShopIikoSyncService shopIikoSyncService;
    private final ShopOrderWorkflowRecorder shopOrderWorkflowRecorder;
    private final ShopOrderWorkflowEventRepository shopOrderWorkflowEventRepository;
    private final PhoneNumberNormalizer phoneNumberNormalizer;
    private final ShopOrderLineBuilder shopOrderLineBuilder;
    private final ShopPromoCodeService shopPromoCodeService;
    private final VenueCustomerService venueCustomerService;
    private final VenueCustomerOrderEligibilityService venueCustomerOrderEligibilityService;
    private final PhoneOrderInviteService phoneOrderInviteService;
    private final ShopFulfillmentScheduleService shopFulfillmentScheduleService;
    private final ShopStripeRefundService shopStripeRefundService;
    private final ShopVenueShiftRepository shopVenueShiftRepository;

    public ShopCheckoutOptionsDTO checkoutOptions(String customerLogin) {
        ShopCheckoutOptionsDTO options = new ShopCheckoutOptionsDTO();
        boolean hasDelivered = shopOrderRepository.existsByCustomerUserLoginAndFulfillmentStatusAndDraftNotTrue(
                customerLogin, ShopFulfillmentStatus.DELIVERED);
        if (!hasDelivered) {
            return options.setCashOnDeliveryEnabled(false)
                    .setCashOnDeliveryBlockReason(ShopCashOnDeliveryBlockReason.NO_PRIOR_DELIVERY);
        }
        User user = userRepository.findById(customerLogin).orElse(null);
        String phone = user != null ? user.getPhone() : null;
        VenueCustomerOrderEligibility eligibility = venueCustomerOrderEligibilityService.check(phone, customerLogin);
        if (eligibility.isEligible()) {
            return options.setCashOnDeliveryEnabled(true)
                    .setCashOnDeliveryBlockReason(ShopCashOnDeliveryBlockReason.NONE);
        }
        return switch (eligibility.getBlockReason()) {
            case UNPAID_DELIVERY_BAN -> options.setCashOnDeliveryEnabled(false)
                    .setCashOnDeliveryBlockReason(ShopCashOnDeliveryBlockReason.UNPAID_DELIVERY_BAN)
                    .setCashOnDeliveryBanDaysLeft(eligibility.getBanDaysLeft());
            case OUTSTANDING_COLLECT_ON_DELIVERY -> options.setCashOnDeliveryEnabled(false)
                    .setCashOnDeliveryBlockReason(ShopCashOnDeliveryBlockReason.OUTSTANDING_LIMIT);
            // PAYMENT_ISSUE stays a venue-only block; the customer cart does not block on it.
            default -> options.setCashOnDeliveryEnabled(true)
                    .setCashOnDeliveryBlockReason(ShopCashOnDeliveryBlockReason.NONE);
        };
    }

    @Transactional
    public ShopOrderDTO createOrder(CreateShopOrderRequestDTO request, String customerLogin) {
        User user = userRepository.findById(customerLogin)
                .orElseThrow(() -> new IllegalStateException("User not found"));
        if (StringUtils.isBlank(user.getPhone())) {
            throw new IllegalArgumentException("Phone number is required to place an order");
        }
        if (ShopPaymentMethods.isCollectOnDelivery(request.getPaymentMethod()) && !isCashOnDeliveryAllowed(customerLogin)) {
            throw new IllegalArgumentException(
                    "Cash or terminal on delivery is available after your first successfully delivered order");
        }
        if (ShopPaymentMethods.isCollectOnDelivery(request.getPaymentMethod())) {
            VenueCustomerOrderEligibility eligibility = venueCustomerOrderEligibilityService.check(user.getPhone(), customerLogin);
            if (!eligibility.isEligible()
                    && (eligibility.getBlockReason() == VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN
                    || eligibility.getBlockReason() == VenueCustomerOrderBlockReason.OUTSTANDING_COLLECT_ON_DELIVERY)) {
                throw new IllegalArgumentException(eligibilityBlockMessage(eligibility));
            }
        }

        List<CreateShopOrderLineDTO> requestedLines = request.getLines();
        if (requestedLines == null || requestedLines.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one line");
        }

        String cityId = ShopCityAliases.normalize(request.getCityId());
        ShopFulfillmentChannel channel = shopFulfillmentScheduleService.resolveChannel(request.getFulfillmentChannel());
        shopFulfillmentScheduleService.assertDeliveryAddress(channel, request.getDeliveryAddress());
        shopFulfillmentScheduleService.validateDesiredReadyAt(cityId, channel, request.getDesiredReadyAt());

        long deliveryFee = shopFulfillmentScheduleService.normalizeDeliveryFeeCents(channel, request.getDeliveryFeeCents());
        ShopOrderLineBuilder.BuiltLines built =
                shopOrderLineBuilder.build(cityId, requestedLines, request.getCheckoutLocale(), channel);
        String orderId = UUID.randomUUID().toString();
        long subtotal = built.subtotalCents();
        ShopOrderTotals totals = new ShopOrderTotals()
                .setSubtotalCents(subtotal)
                .setDeliveryFeeCents(deliveryFee)
                .setTotalCents(subtotal + deliveryFee);
        String promoCode = request.getPromoCode();
        if (promoCode != null && !promoCode.isBlank()) {
            AppliedPromoCodeDTO applied = shopPromoCodeService.apply(
                    promoCode, cityId, request.getBranchId(), orderId, customerLogin, customerLogin, subtotal, deliveryFee);
            totals.setDiscountCents(applied.getDiscountCents())
                    .setPromoCode(applied.getCode())
                    .setPromoCodeId(applied.getPromoCodeId())
                    .setTotalCents(subtotal + deliveryFee - applied.getDiscountCents());
        }

        ShopCashChange.validateForCreate(request.getPaymentMethod(), request.getCashTenderedCents(), totals.getTotalCents());

        ShopDeliveryAddressSnapshot deliveryAddress = channel.isPickup()
                ? UserDeliveryAddressBookService.toSnapshotOrNull(request.getDeliveryAddress())
                : UserDeliveryAddressBookService.toSnapshotStatic(request.getDeliveryAddress());

        if (request.getPaymentMethod() == ShopPaymentMethod.CARD) {
            return startCardCheckout(
                    orderId,
                    cityId,
                    request.getBranchId(),
                    customerLogin,
                    built.items(),
                    totals,
                    deliveryAddress,
                    channel,
                    request.getDesiredReadyAt(),
                    user,
                    request.getCheckoutLocale(),
                    request.getDeviceLocale(),
                    request.getReturnOrigin());
        }

        if (!ShopPaymentMethods.isCollectOnDelivery(request.getPaymentMethod())) {
            throw new IllegalArgumentException("Unsupported payment method");
        }

        LocalDateTime now = LocalDateTime.now();
        ShopOrder order = new ShopOrder()
                .setId(orderId)
                .setCityId(cityId)
                .setBranchId(request.getBranchId())
                .setCustomerUserLogin(customerLogin)
                .setPaymentMethod(request.getPaymentMethod())
                .setPaymentStatus(ShopPaymentStatus.UNPAID)
                .setFulfillmentStatus(ShopFulfillmentStatus.NEW)
                .setDraft(false)
                .setItems(built.items())
                .setTotals(totals)
                .setDeliveryAddress(deliveryAddress)
                .setFulfillmentChannel(channel)
                .setDesiredReadyAt(request.getDesiredReadyAt())
                .setCustomerLocale(request.getCheckoutLocale())
                .setCashTenderedCents(
                        request.getPaymentMethod() == ShopPaymentMethod.CASH_ON_DELIVERY
                                ? request.getCashTenderedCents()
                                : null)
                .setCreatedAt(now)
                .setUpdatedAt(now);

        order = shopOrderRepository.save(order);
        shopOrderWorkflowRecorder.recordOrderCreated(order.getId(), customerLogin);
        if (!channel.isPickup()) {
            userDeliveryAddressBookService.recordAddressUsedForOrder(customerLogin, request.getDeliveryAddress());
        }
        shopIikoSyncService.syncCreatedOrder(order, user, built.allProductsById());
        order = shopOrderRepository.save(order);
        return ShopOrderDTO.fromEntity(order, built.allProductsById());
    }

    @Transactional
    public ShopOrderDTO createVenueOrder(CreateVenueShopOrderRequestDTO request, String staffLogin) {
        String cityId = shopStaffCityService.requireStaffCityId(staffLogin);
        String normalizedPhone = phoneNumberNormalizer.normalize(request.getCustomerPhone());

        List<CreateShopOrderLineDTO> requestedLines = request.getLines();
        if (requestedLines == null || requestedLines.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one line");
        }

        ShopFulfillmentChannel channel = shopFulfillmentScheduleService.resolveChannel(request.getFulfillmentChannel());
        shopFulfillmentScheduleService.assertDeliveryAddress(channel, request.getDeliveryAddress());
        shopFulfillmentScheduleService.validateDesiredReadyAt(cityId, channel, request.getDesiredReadyAt());
        long deliveryFee = shopFulfillmentScheduleService.normalizeDeliveryFeeCents(channel, request.getDeliveryFeeCents());

        ShopOrderLineBuilder.BuiltLines builtLines =
                shopOrderLineBuilder.build(cityId, requestedLines, request.getCustomerLocale(), channel);

        ShopDeliveryAddressSnapshot deliveryAddress = channel.isPickup()
                ? UserDeliveryAddressBookService.toSnapshotOrNull(request.getDeliveryAddress())
                : UserDeliveryAddressBookService.toSnapshotStatic(request.getDeliveryAddress());

        if (!ShopPaymentMethods.isVenueCreatable(request.getPaymentMethod())) {
            throw new IllegalArgumentException("Venue orders support cash or terminal on delivery only");
        }

        Optional<User> existingCustomer = userRepository.findByPhone(normalizedPhone);
        venueCustomerOrderEligibilityService.assertEligible(
                normalizedPhone,
                existingCustomer.map(User::getLogin).orElse(null));

        User customerAccount = existingCustomer.orElse(null);
        boolean createdNewAccount = false;
        if (customerAccount == null) {
            customerAccount = venueCustomerService.createPhoneOnlyAccount(
                    normalizedPhone,
                    request.getCustomerFirstName(),
                    request.getCustomerLastName(),
                    request.getCustomerLocale());
            createdNewAccount = true;
        }
        String customerLogin = customerAccount.getLogin();

        String orderId = UUID.randomUUID().toString();
        long subtotal = builtLines.subtotalCents();
        ShopOrderTotals totals = new ShopOrderTotals()
                .setSubtotalCents(subtotal)
                .setDeliveryFeeCents(deliveryFee)
                .setTotalCents(subtotal + deliveryFee);
        String venuePromoCode = request.getPromoCode();
        if (venuePromoCode != null && !venuePromoCode.isBlank()) {
            AppliedPromoCodeDTO applied = shopPromoCodeService.apply(
                    venuePromoCode, cityId, shopStaffCityService.getStaffBranchIdOrNull(staffLogin), orderId, customerLogin, customerLogin, subtotal, deliveryFee);
            totals.setDiscountCents(applied.getDiscountCents())
                    .setPromoCode(applied.getCode())
                    .setPromoCodeId(applied.getPromoCodeId())
                    .setTotalCents(subtotal + deliveryFee - applied.getDiscountCents());
        }

        ShopCashChange.validateForCreate(
                request.getPaymentMethod(),
                request.getCashTenderedCents(),
                totals.getTotalCents());

        LocalDateTime now = LocalDateTime.now();
        ShopOrder order = new ShopOrder()
                .setId(orderId)
                .setCityId(cityId)
                .setBranchId(shopStaffCityService.getStaffBranchIdOrNull(staffLogin))
                .setCustomerUserLogin(customerLogin)
                .setPaymentMethod(request.getPaymentMethod())
                .setPaymentStatus(ShopPaymentStatus.UNPAID)
                .setFulfillmentStatus(ShopFulfillmentStatus.NEW)
                .setDraft(false)
                .setItems(builtLines.items())
                .setTotals(totals)
                .setDeliveryAddress(deliveryAddress)
                .setFulfillmentChannel(channel)
                .setDesiredReadyAt(request.getDesiredReadyAt())
                .setCustomerLocale(request.getCustomerLocale())
                .setPartySize(request.getPartySize())
                .setCashTenderedCents(
                        request.getPaymentMethod() == ShopPaymentMethod.CASH_ON_DELIVERY
                                ? request.getCashTenderedCents()
                                : null)
                .setCreatedAt(now)
                .setUpdatedAt(now)
                .setParameters(Map.of(
                        "phoneConfirmedByStaff", true,
                        "venueQuickOrder", true));

        order = shopOrderRepository.save(order);
        shopOrderWorkflowRecorder.recordOrderCreated(order.getId(), staffLogin);

        if (!channel.isPickup()) {
            userDeliveryAddressBookService.recordAddressUsedForOrder(customerLogin, request.getDeliveryAddress());
        }

        shopIikoSyncService.syncCreatedOrder(order, customerAccount, builtLines.allProductsById());
        order = shopOrderRepository.save(order);

        if (createdNewAccount || VenueCustomerAccountStatusResolver.isPhoneOnlyAccount(customerAccount)) {
            phoneOrderInviteService.issueInvite(customerAccount, order);
        }

        return toVenueOrderDto(order);
    }

    @Transactional
    public ShopOrderDTO markVenueOrderPhoneConfirmed(String orderId, String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!ShopCityAliases.sameCity(city, order.getCityId())) {
            throw new IllegalStateException("Order is not in your city");
        }
        if (order.getFulfillmentStatus() != ShopFulfillmentStatus.NEW) {
            throw new IllegalStateException("Phone confirmation can only be set while the order is NEW");
        }
        java.util.Map<String, Object> params = order.getParameters() != null
                ? new java.util.HashMap<>(order.getParameters())
                : new java.util.HashMap<>();
        params.put("phoneConfirmedByStaff", true);
        order.setParameters(params);
        order.setUpdatedAt(LocalDateTime.now());
        return toVenueOrderDto(shopOrderRepository.save(order));
    }

    @Transactional
    public ShopOrderDTO addLinesToVenueOrder(String orderId, AddVenueOrderLinesRequestDTO request, String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!ShopCityAliases.sameCity(city, order.getCityId())) {
            throw new IllegalStateException("Order is not in your city");
        }
        if (order.getFulfillmentStatus() != ShopFulfillmentStatus.NEW
                && order.getFulfillmentStatus() != ShopFulfillmentStatus.PREPARING) {
            throw new IllegalStateException("Lines can only be added while the order is NEW or PREPARING");
        }
        if (request.getLines() == null || request.getLines().isEmpty()) {
            throw new IllegalArgumentException("At least one line is required");
        }

        ShopFulfillmentChannel channel = ShopFulfillmentChannel.orDelivery(order.getFulfillmentChannel());
        ShopOrderLineBuilder.BuiltLines built =
                shopOrderLineBuilder.build(order.getCityId(), request.getLines(), order.getCustomerLocale(), channel);

        List<ShopOrderLineItem> items = order.getItems() != null ? new ArrayList<>(order.getItems()) : new ArrayList<>();
        LocalDateTime addedAt = LocalDateTime.now();
        boolean cardPaid = isCardPaid(order);
        for (ShopOrderLineItem line : built.items()) {
            line.setAddedByLogin(staffLogin);
            line.setAddedAt(addedAt);
            if (line.getSelectedOptions() != null) {
                for (ShopOrderSelectedOptionSnapshot opt : line.getSelectedOptions()) {
                    opt.setAddedByLogin(staffLogin);
                    opt.setAddedAt(addedAt);
                }
            }
            if (cardPaid) {
                markLineAddedAfterPayment(line);
            }
        }
        items.addAll(built.items());
        order.setItems(items);

        ShopOrderTotals totals = order.getTotals() != null ? order.getTotals() : new ShopOrderTotals();
        long deliveryFee = totals.getDeliveryFeeCents();
        long newSubtotal = totals.getSubtotalCents() + built.subtotalCents();
        totals.setSubtotalCents(newSubtotal).setDeliveryFeeCents(deliveryFee).setTotalCents(newSubtotal + deliveryFee);
        order.setTotals(totals);

        order.setUpdatedAt(LocalDateTime.now());
        order = shopOrderRepository.save(order);
        shopOrderWorkflowRecorder.recordOrderCreated(order.getId(), staffLogin);

        User iikoUser = resolveIikoUserForOrder(order);
        if (iikoUser != null) {
            shopIikoSyncService.syncCreatedOrder(order, iikoUser, loadProductsForOrder(order));
            order = shopOrderRepository.save(order);
        }
        return toVenueOrderDto(order);
    }

    @Transactional
    public ShopOrderDTO addOptionToVenueOrderLine(
            String orderId, String productId, AddVenueOrderLineOptionRequestDTO request, String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!ShopCityAliases.sameCity(city, order.getCityId())) {
            throw new IllegalStateException("Order is not in your city");
        }
        if (order.getFulfillmentStatus() != ShopFulfillmentStatus.NEW
                && order.getFulfillmentStatus() != ShopFulfillmentStatus.PREPARING) {
            throw new IllegalStateException("Options can only be added while the order is NEW or PREPARING");
        }

        ShopOrderLineItem line = (order.getItems() == null ? List.<ShopOrderLineItem>of() : order.getItems()).stream()
                .filter(it -> productId.equals(it.getProductId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Order line not found for product " + productId));

        ShopProduct baseProduct = shopProductRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Base product not found: " + productId));
        ShopProduct optionProduct = shopProductRepository.findById(request.getOptionProductId())
                .orElseThrow(() -> new IllegalArgumentException("Option product not found: " + request.getOptionProductId()));
        if (!optionProduct.isActive()) {
            throw new IllegalArgumentException("Option product is not active: " + request.getOptionProductId());
        }
        if (optionProduct.getCategory() != ShopProductCategory.extras) {
            throw new IllegalArgumentException("Selected option must be from extras catalog: " + request.getOptionProductId());
        }
        ShopOrderLineBuilder.assertProductInCity(optionProduct, order.getCityId());
        if (!ShopOrderLineBuilder.isOptionAllowedForProduct(baseProduct, optionProduct.getId())) {
            throw new IllegalArgumentException("Option is not allowed for this product: " + optionProduct.getId());
        }

        int optQty = request.getQuantity() > 0 ? request.getQuantity() : 1;
        long optDelta = optionProduct.getPriceCents() * optQty;
        LocalDateTime now = LocalDateTime.now();
        ShopOrderSelectedOptionSnapshot snapshot = new ShopOrderSelectedOptionSnapshot()
                .setGroupId(optionProduct.getId())
                .setGroupNameSnapshot(optionProduct.getId())
                .setOptionId(optionProduct.getId())
                .setOptionNameSnapshot(ShopOrderLineBuilder.resolveNameSnapshot(optionProduct, order.getCustomerLocale()))
                .setQuantity(optQty)
                .setPriceDeltaCents(optDelta)
                .setAddedAfterPayment(isCardPaid(order))
                .setAddedByLogin(staffLogin)
                .setAddedAt(now);

        List<ShopOrderSelectedOptionSnapshot> options = line.getSelectedOptions() != null
                ? new ArrayList<>(line.getSelectedOptions()) : new ArrayList<>();
        options.add(snapshot);
        line.setSelectedOptions(options);

        long newDelta = line.getSelectedOptionsUnitDeltaCents() + optDelta;
        line.setSelectedOptionsUnitDeltaCents(newDelta);
        long newUnit = line.getBaseUnitPriceCents() + newDelta;
        line.setUnitPriceCents(newUnit);
        line.setLineTotalCents(newUnit * line.getQuantity());

        ShopOrderTotals totals = order.getTotals() != null ? order.getTotals() : new ShopOrderTotals();
        long deliveryFee = totals.getDeliveryFeeCents();
        long newSubtotal = totals.getSubtotalCents() + optDelta * line.getQuantity();
        totals.setSubtotalCents(newSubtotal).setDeliveryFeeCents(deliveryFee).setTotalCents(newSubtotal + deliveryFee);
        order.setTotals(totals);
        order.setUpdatedAt(LocalDateTime.now());
        order = shopOrderRepository.save(order);
        shopOrderWorkflowRecorder.recordOrderCreated(order.getId(), staffLogin);

        User iikoUser = resolveIikoUserForOrder(order);
        if (iikoUser != null) {
            shopIikoSyncService.syncCreatedOrder(order, iikoUser, loadProductsForOrder(order));
            order = shopOrderRepository.save(order);
        }
        return toVenueOrderDto(order);
    }

    @Transactional
    public ShopOrderDTO removeOptionFromVenueOrderLine(
            String orderId, String productId, String optionProductId, String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!ShopCityAliases.sameCity(city, order.getCityId())) {
            throw new IllegalStateException("Order is not in your city");
        }
        if (order.getFulfillmentStatus() != ShopFulfillmentStatus.NEW
                && order.getFulfillmentStatus() != ShopFulfillmentStatus.PREPARING) {
            throw new IllegalStateException("Options can only be removed while the order is NEW or PREPARING");
        }

        ShopOrderLineItem line = (order.getItems() == null ? List.<ShopOrderLineItem>of() : order.getItems()).stream()
                .filter(it -> productId.equals(it.getProductId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Order line not found for product " + productId));

        List<ShopOrderSelectedOptionSnapshot> current = line.getSelectedOptions() != null
                ? new ArrayList<>(line.getSelectedOptions()) : new ArrayList<>();
        List<ShopOrderSelectedOptionSnapshot> removed = new ArrayList<>();
        List<ShopOrderSelectedOptionSnapshot> kept = new ArrayList<>();
        for (ShopOrderSelectedOptionSnapshot snapshot : current) {
            if (optionProductId.equals(snapshot.getOptionId())) {
                removed.add(snapshot);
            } else {
                kept.add(snapshot);
            }
        }
        if (removed.isEmpty()) {
            throw new IllegalArgumentException("Option not found on this line: " + optionProductId);
        }

        long removedUnitDelta = removed.stream().mapToLong(ShopOrderSelectedOptionSnapshot::getPriceDeltaCents).sum();
        line.setSelectedOptions(kept);
        long newDelta = line.getSelectedOptionsUnitDeltaCents() - removedUnitDelta;
        line.setSelectedOptionsUnitDeltaCents(newDelta);
        long newUnit = line.getBaseUnitPriceCents() + newDelta;
        line.setUnitPriceCents(newUnit);
        line.setLineTotalCents(newUnit * line.getQuantity());

        ShopOrderTotals totals = order.getTotals() != null ? order.getTotals() : new ShopOrderTotals();
        long deliveryFee = totals.getDeliveryFeeCents();
        long newSubtotal = totals.getSubtotalCents() - removedUnitDelta * line.getQuantity();
        totals.setSubtotalCents(newSubtotal).setDeliveryFeeCents(deliveryFee).setTotalCents(newSubtotal + deliveryFee);
        order.setTotals(totals);
        order.setUpdatedAt(LocalDateTime.now());
        order = shopOrderRepository.save(order);
        shopOrderWorkflowRecorder.recordOrderCreated(order.getId(), staffLogin);

        User iikoUser = resolveIikoUserForOrder(order);
        if (iikoUser != null) {
            shopIikoSyncService.syncCreatedOrder(order, iikoUser, loadProductsForOrder(order));
            order = shopOrderRepository.save(order);
        }
        return toVenueOrderDto(order);
    }

    @Transactional
    public ShopOrderDTO removeLineFromVenueOrder(String orderId, int lineIndex, String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!ShopCityAliases.sameCity(city, order.getCityId())) {
            throw new IllegalStateException("Order is not in your city");
        }
        if (order.getFulfillmentStatus() != ShopFulfillmentStatus.NEW
                && order.getFulfillmentStatus() != ShopFulfillmentStatus.PREPARING) {
            throw new IllegalStateException("Lines can only be removed while the order is NEW or PREPARING");
        }

        List<ShopOrderLineItem> items = order.getItems() != null
                ? new ArrayList<>(order.getItems()) : new ArrayList<>();
        if (lineIndex < 0 || lineIndex >= items.size()) {
            throw new IllegalArgumentException("Invalid line index: " + lineIndex);
        }
        if (items.size() <= 1) {
            throw new IllegalStateException("Cannot remove the last line from an order");
        }

        ShopOrderLineItem line = items.get(lineIndex);
        assertVenueLineRemovable(line, order);

        long removedCents = line.getLineTotalCents() > 0
                ? line.getLineTotalCents()
                : line.getUnitPriceCents() * (long) line.getQuantity();
        items.remove(lineIndex);
        order.setItems(items);

        ShopOrderTotals totals = order.getTotals() != null ? order.getTotals() : new ShopOrderTotals();
        long deliveryFee = totals.getDeliveryFeeCents();
        long discount = totals.getDiscountCents();
        long newSubtotal = Math.max(0L, totals.getSubtotalCents() - removedCents);
        totals.setSubtotalCents(newSubtotal)
                .setDeliveryFeeCents(deliveryFee)
                .setTotalCents(Math.max(0L, newSubtotal + deliveryFee - discount));
        order.setTotals(totals);

        order.setUpdatedAt(LocalDateTime.now());
        order = shopOrderRepository.save(order);
        shopOrderWorkflowRecorder.recordOrderCreated(order.getId(), staffLogin);

        User iikoUser = resolveIikoUserForOrder(order);
        if (iikoUser != null) {
            shopIikoSyncService.syncCreatedOrder(order, iikoUser, loadProductsForOrder(order));
            order = shopOrderRepository.save(order);
        }
        return toVenueOrderDto(order);
    }

    private void assertVenueLineRemovable(ShopOrderLineItem line, ShopOrder order) {
        ShopFulfillmentStatus status = order.getFulfillmentStatus();
        if (status == ShopFulfillmentStatus.PREPARING && line.isPackedByVenue()) {
            throw new IllegalStateException("Cannot remove a line that is already packed");
        }
        if (isCardPaid(order)) {
            boolean staffAdded = line.getAddedAt() != null || line.isAddedAfterPayment();
            if (!staffAdded) {
                throw new IllegalStateException(
                        "Paid card order lines cannot be removed; only post-payment additions can be deleted");
            }
            return;
        }
        if (ShopPaymentMethods.isCollectOnDelivery(order.getPaymentMethod())
                && order.getPaymentStatus() == ShopPaymentStatus.UNPAID) {
            return;
        }
        boolean staffAdded = line.getAddedAt() != null || line.isAddedAfterPayment();
        if (!staffAdded) {
            throw new IllegalStateException(
                    "Only unpaid or staff-added lines can be removed from this order");
        }
    }

    private User resolveIikoUserForOrder(ShopOrder order) {
        String login = order.getCustomerUserLogin();
        if (login != null && !login.isBlank()) {
            User found = userRepository.findById(login).orElse(null);
            if (found != null) return found;
        }
        String phone = order.getGuestCustomerPhone();
        if (phone != null && !phone.isBlank()) {
            Optional<User> byPhone = userRepository.findByPhone(phone);
            if (byPhone.isPresent()) return byPhone.get();
        }
        return new User()
                .setPhone(order.getGuestCustomerPhone())
                .setFirstName(defaultGuestName(order.getGuestCustomerFirstName(), "Phone"))
                .setLastName(defaultGuestName(order.getGuestCustomerLastName(), "Customer"));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String defaultGuestName(String value, String fallback) {
        String trimmed = trimToNull(value);
        return trimmed != null ? trimmed : fallback;
    }

    private ShopOrderDTO startCardCheckout(
            String orderId,
            String cityId,
            String branchId,
            String customerLogin,
            List<ShopOrderLineItem> items,
            ShopOrderTotals totals,
            ShopDeliveryAddressSnapshot deliveryAddress,
            ShopFulfillmentChannel fulfillmentChannel,
            Instant desiredReadyAt,
            User user,
            String checkoutLocale,
            String deviceLocale,
            String returnOrigin) {
        LocalDateTime now = LocalDateTime.now();
        ShopOrder order = new ShopOrder()
                .setId(orderId)
                .setCityId(cityId)
                .setBranchId(branchId)
                .setCustomerUserLogin(customerLogin)
                .setPaymentMethod(ShopPaymentMethod.CARD)
                .setPaymentStatus(ShopPaymentStatus.UNPAID)
                .setFulfillmentStatus(ShopFulfillmentStatus.NEW)
                .setDraft(true)
                .setItems(items)
                .setTotals(totals)
                .setDeliveryAddress(deliveryAddress)
                .setFulfillmentChannel(fulfillmentChannel)
                .setDesiredReadyAt(desiredReadyAt)
                .setCustomerLocale(checkoutLocale)
                .setCreatedAt(now)
                .setUpdatedAt(now);
        order = shopOrderRepository.save(order);

        try {
            Session session = shopCheckoutStripeService.createOrderPaymentSession(
                    order.getId(),
                    order.getTotals().getTotalCents(),
                    user.getEmail(),
                    ShopStripeCheckoutLocaleResolver.resolve(checkoutLocale, deviceLocale),
                    returnOrigin);
            order.setStripeCheckoutSessionId(session.getId());
            shopOrderRepository.save(order);
            return new ShopOrderDTO()
                    .setId(order.getId())
                    .setPaymentMethod(ShopPaymentMethod.CARD)
                    .setStripeCheckoutSessionId(session.getId())
                    .setStripeCheckoutUrl(session.getUrl());
        } catch (StripeException e) {
            shopOrderRepository.deleteById(order.getId());
            throw new IllegalStateException("Failed to start card payment: " + e.getMessage(), e);
        }
    }

    public List<ShopOrderDTO> listMine(String login) {
        return shopOrderRepository
                .findByCustomerUserLoginAndDraftNotTrueOrderByCreatedAtDesc(
                        login, Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream()
                .map(o -> ShopOrderDTO.fromEntity(o, loadProductsForOrder(o)))
                .toList();
    }

    public List<ShopOrderDTO> listVenueOrders(String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        return shopOrderRepository
                .findByCityIdInAndDraftNotTrueOrderByCreatedAtDesc(
                        ShopCityAliases.aliasesForQuery(city), Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream()
                .map(this::toVenueOrderDto)
                .toList();
    }

    public List<ShopVenueCourierDTO> listVenueCouriers(String staffLogin) {
        return resolveAssignableCouriers(staffLogin).stream()
                .map(u -> new ShopVenueCourierDTO()
                        .setLogin(u.getLogin())
                        .setFirstName(u.getFirstName())
                        .setLastName(u.getLastName())
                        .setPhone(u.getPhone()))
                .sorted(Comparator.comparing(ShopVenueCourierDTO::getLastName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ShopVenueCourierDTO::getFirstName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ShopVenueCourierDTO::getLogin, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Couriers with the {@code COURIER} account role for the venue city, plus active shift members
     * currently filling the courier slot (e.g. venue staff covering delivery tonight).
     */
    private List<User> resolveAssignableCouriers(String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        List<String> aliases = ShopCityAliases.aliasesForQuery(city);
        LinkedHashMap<String, User> byLogin = new LinkedHashMap<>();
        for (User user : userRepository.findActiveCouriersForShopCities(aliases)) {
            byLogin.put(user.getLogin(), user);
        }
        shopVenueShiftRepository.findFirstByCityIdAndEndedAtIsNull(city).ifPresent(shift -> {
            for (ShopVenueShiftMember member : shift.getMembers()) {
                if (member.getRemovedAt() != null || !"COURIER".equals(member.getRole())) {
                    continue;
                }
                String login = member.getLogin();
                if (login == null || login.isBlank() || byLogin.containsKey(login)) {
                    continue;
                }
                userRepository.findById(login).filter(User::isActive).ifPresent(user -> byLogin.put(login, user));
            }
        });
        return new ArrayList<>(byLogin.values());
    }

    private boolean isAssignableCourier(String courierLogin, String staffCity) {
        if (courierLogin == null || courierLogin.isBlank()) {
            return false;
        }
        List<String> aliases = ShopCityAliases.aliasesForQuery(staffCity);
        if (userRepository.findActiveCourierForLoginAndShopCities(courierLogin, aliases).isPresent()) {
            return true;
        }
        String city = ShopCityAliases.normalize(staffCity);
        return shopVenueShiftRepository
                .findFirstByCityIdAndEndedAtIsNull(city)
                .map(shift -> shift.getMembers().stream().anyMatch(member ->
                        member.getRemovedAt() == null
                                && "COURIER".equals(member.getRole())
                                && courierLogin.equals(member.getLogin())))
                .orElse(false);
    }

    private ShopOrderDTO toVenueOrderDto(ShopOrder o) {
        ShopOrderDTO dto = ShopOrderDTO.fromEntity(o, loadProductsForOrder(o));
        String login = o.getCustomerUserLogin();
        if (login != null && !login.isBlank()) {
            userRepository.findById(login).ifPresent(u -> dto
                    .setCustomerFirstName(u.getFirstName())
                    .setCustomerLastName(u.getLastName())
                    .setCustomerPhone(u.getPhone()));
        } else {
            dto.setCustomerFirstName(o.getGuestCustomerFirstName())
                    .setCustomerLastName(o.getGuestCustomerLastName())
                    .setCustomerPhone(o.getGuestCustomerPhone());
        }
        return dto;
    }

    /** {@code true} when the order was already paid online by card — add-ons added afterwards are due at delivery. */
    private boolean isCardPaid(ShopOrder order) {
        return order.getPaymentMethod() == ShopPaymentMethod.CARD
                && order.getPaymentStatus() == ShopPaymentStatus.PAID;
    }

    private void markLineAddedAfterPayment(ShopOrderLineItem line) {
        line.setAddedAfterPayment(true);
        if (line.getSelectedOptions() != null) {
            line.getSelectedOptions().forEach(opt -> opt.setAddedAfterPayment(true));
        }
    }

    public List<ShopOrderWorkflowEventDTO> listVenueOrderWorkflowEvents(String orderId, String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!ShopCityAliases.sameCity(city, order.getCityId())) {
            throw new IllegalStateException("Order is not in your city");
        }
        return shopOrderWorkflowEventRepository.findByOrderIdOrderByOccurredAtAsc(orderId).stream()
                .map(ShopOrderWorkflowEventDTO::fromEntity)
                .toList();
    }

    @Transactional
    public ShopOrderDTO updateVenueOrderFulfillment(
            String orderId,
            UpdateVenueOrderFulfillmentRequestDTO request,
            String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!ShopCityAliases.sameCity(city, order.getCityId())) {
            throw new IllegalStateException("Order is not in your city");
        }
        ShopFulfillmentStatus status = order.getFulfillmentStatus();
        if (status != ShopFulfillmentStatus.NEW
                && status != ShopFulfillmentStatus.PREPARING
                && status != ShopFulfillmentStatus.READY_FOR_PICKUP) {
            throw new IllegalStateException(
                    "Fulfillment can only be changed while the order is NEW, PREPARING, or READY_FOR_PICKUP");
        }

        ShopFulfillmentChannel channel = shopFulfillmentScheduleService.resolveChannel(request.getFulfillmentChannel());
        Instant desiredReadyAt = Boolean.TRUE.equals(request.getAsap()) ? null : request.getDesiredReadyAt();
        if (!Boolean.TRUE.equals(request.getAsap()) && desiredReadyAt == null) {
            throw new IllegalArgumentException("desiredReadyAt is required unless asap is true");
        }
        shopFulfillmentScheduleService.assertDeliveryAddress(channel, request.getDeliveryAddress());
        shopFulfillmentScheduleService.validateDesiredReadyAt(order.getCityId(), channel, desiredReadyAt);
        long newFee = shopFulfillmentScheduleService.normalizeDeliveryFeeCents(channel, request.getDeliveryFeeCents());

        ShopDeliveryAddressSnapshot deliveryAddress = channel.isPickup()
                ? UserDeliveryAddressBookService.toSnapshotOrNull(request.getDeliveryAddress())
                : UserDeliveryAddressBookService.toSnapshotStatic(request.getDeliveryAddress());

        ShopOrderTotals totals = order.getTotals() != null ? order.getTotals() : new ShopOrderTotals();
        long subtotal = totals.getSubtotalCents();
        long discount = shopPromoCodeService.recomputeDiscountCents(
                totals.getPromoCodeId(), subtotal, newFee, totals.getDiscountCents());
        long newTotal = Math.max(0L, subtotal + newFee - discount);

        totals.setSubtotalCents(subtotal)
                .setDeliveryFeeCents(newFee)
                .setDiscountCents(discount)
                .setTotalCents(newTotal);
        order.setTotals(totals);
        order.setFulfillmentChannel(channel);
        order.setDesiredReadyAt(desiredReadyAt);
        order.setDeliveryAddress(deliveryAddress);

        if (channel.isPickup() && StringUtils.isNotBlank(order.getAssignedCourierLogin())) {
            String previousCourier = order.getAssignedCourierLogin();
            order.setAssignedCourierLogin(null);
            shopOrderWorkflowRecorder.recordCourierAssigned(order.getId(), null, staffLogin);
            log.info("Cleared courier {} after switching order {} to pickup", previousCourier, order.getId());
        }

        long effectivePaid = ShopDeliveryFeeSettlement.effectivePaidCents(
                order.getPaidAmountCents(), order.getCashRefundedToCustomerCents());
        if (newTotal > effectivePaid) {
            order.setSurchargeCollectedAt(null);
        }

        if (!channel.isPickup() && request.getDeliveryAddress() != null
                && StringUtils.isNotBlank(order.getCustomerUserLogin())) {
            userDeliveryAddressBookService.recordAddressUsedForOrder(
                    order.getCustomerUserLogin(), request.getDeliveryAddress());
        }

        order.setUpdatedAt(LocalDateTime.now());
        shopOrderWorkflowRecorder.recordFulfillmentPlanChanged(
                order.getId(),
                staffLogin,
                channel.name()
                        + " fee="
                        + newFee
                        + " total="
                        + newTotal);

        User iikoUser = resolveIikoUserForOrder(order);
        if (iikoUser != null) {
            shopIikoSyncService.syncCreatedOrder(order, iikoUser, loadProductsForOrder(order));
        }
        return toVenueOrderDto(shopOrderRepository.save(order));
    }

    /**
     * Records a Stripe refund id and lowers {@link ShopOrder#getPaidAmountCents()} once.
     * Webhook and the venue fulfillment patch share this so retries cannot double-count.
     */
    public void applyRecordedStripeRefund(String orderId, String refundId, long amountCents) {
        if (StringUtils.isBlank(orderId) || StringUtils.isBlank(refundId) || amountCents <= 0) {
            return;
        }
        ShopOrder order = shopOrderRepository.findById(orderId).orElse(null);
        if (order == null) {
            return;
        }
        applyRecordedStripeRefund(order, refundId, amountCents);
        shopOrderRepository.save(order);
    }

    private void applyRecordedStripeRefund(ShopOrder order, String refundId, long amountCents) {
        List<String> ids = order.getStripeRefundIds() != null
                ? new ArrayList<>(order.getStripeRefundIds())
                : new ArrayList<>();
        if (ids.contains(refundId)) {
            return;
        }
        ids.add(refundId);
        order.setStripeRefundIds(ids);
        order.setPaidAmountCents(Math.max(0L, order.getPaidAmountCents() - amountCents));
    }

    @Transactional
    public ShopOrderDTO patchVenueOrder(String orderId, VenuePatchShopOrderDTO body, String staffLogin) {
        String city = shopStaffCityService.requireStaffCityId(staffLogin);
        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!ShopCityAliases.sameCity(city, order.getCityId())) {
            throw new IllegalStateException("Order is not in your city");
        }

        if (Boolean.TRUE.equals(body.getRestoreCancelled())) {
            ShopFulfillmentStatus target = body.getRestoreToFulfillmentStatus();
            if (target == null) {
                target = ShopOrderRestoreSupport.resolveStatusBeforeCancellation(order);
            }
            applyRestoreCancellation(order, target, staffLogin);
            assertVenueCourierAssignment(order, city);
            return toVenueOrderDto(shopOrderRepository.save(order));
        }

        if (body.getLinePacked() != null
                && (body.getLinePackedIndex() != null
                || (body.getLinePackedProductId() != null && !body.getLinePackedProductId().isBlank()))) {
            if (order.getFulfillmentStatus() != ShopFulfillmentStatus.PREPARING) {
                throw new IllegalStateException("Packing checklist can only change while order is PREPARING");
            }
            List<ShopOrderLineItem> items = order.getItems();
            if (items == null || items.isEmpty()) {
                throw new IllegalArgumentException("Product line not found in order");
            }
            ShopOrderLineItem target = null;
            if (body.getLinePackedIndex() != null) {
                int idx = body.getLinePackedIndex();
                if (idx < 0 || idx >= items.size()) {
                    throw new IllegalArgumentException("Product line not found in order");
                }
                target = items.get(idx);
            } else {
                for (ShopOrderLineItem item : items) {
                    if (body.getLinePackedProductId().equals(item.getProductId())) {
                        target = item;
                        break;
                    }
                }
            }
            if (target == null) {
                throw new IllegalArgumentException("Product line not found in order");
            }
            target.setPackedByVenue(Boolean.TRUE.equals(body.getLinePacked()));
            shopOrderWorkflowRecorder.recordLinePackToggled(
                    order.getId(),
                    target.getProductId(),
                    Boolean.TRUE.equals(body.getLinePacked()),
                    staffLogin);
            tryPromoteToReadyWhenAllPacked(order, staffLogin);
        }

        if (body.getCashCreditReturned() != null) {
            applyCashCreditReturned(order, body.getCashCreditReturned(), staffLogin);
        }

        if (body.getFulfillmentStatus() != null) {
            if (body.getFulfillmentStatus() == ShopFulfillmentStatus.CANCELLED) {
                applyCancellation(order, body, staffLogin);
            } else {
                if (body.getFulfillmentStatus() == ShopFulfillmentStatus.READY_FOR_PICKUP
                        && order.getFulfillmentStatus() == ShopFulfillmentStatus.PREPARING
                        && !allLinesPacked(order)) {
                    throw new IllegalStateException("All order lines must be packed before moving to READY_FOR_PICKUP");
                }
                shopOrderStateService.assertVenueTransition(
                        order.getFulfillmentStatus(),
                        body.getFulfillmentStatus(),
                        order.getFulfillmentChannel());
                changeFulfillmentStatus(order, body.getFulfillmentStatus(), staffLogin);
                if (ShopFulfillmentChannel.orDelivery(order.getFulfillmentChannel()).isPickup()
                        && order.getFulfillmentStatus() == ShopFulfillmentStatus.DELIVERED
                        && ShopPaymentMethods.isCollectOnDelivery(order.getPaymentMethod())
                        && order.getPaymentStatus() == ShopPaymentStatus.UNPAID) {
                    ShopPaymentStatus previousPayment = order.getPaymentStatus();
                    order.setPaymentStatus(ShopPaymentStatus.PAID);
                    shopOrderWorkflowRecorder.recordPaymentChanged(
                            order.getId(), previousPayment, ShopPaymentStatus.PAID, staffLogin);
                }
            }
        }
        if (body.getAssignedCourierLogin() != null) {
            if (ShopFulfillmentChannel.orDelivery(order.getFulfillmentChannel()).isPickup()
                    && StringUtils.isNotBlank(body.getAssignedCourierLogin())) {
                throw new IllegalStateException("Pickup orders cannot be assigned to a courier");
            }
            String previousCourier = order.getAssignedCourierLogin();
            String nextCourier = body.getAssignedCourierLogin().isBlank()
                    ? null
                    : body.getAssignedCourierLogin().trim();
            order.setAssignedCourierLogin(nextCourier);
            if (!Objects.equals(previousCourier, nextCourier)) {
                shopOrderWorkflowRecorder.recordCourierAssigned(order.getId(), nextCourier, staffLogin);
            }
        }

        if (body.getCashTenderedCents() != null) {
            if (order.getPaymentStatus() != ShopPaymentStatus.UNPAID) {
                throw new IllegalStateException("Cash tendered amount can only be changed on unpaid orders");
            }
            if (order.getFulfillmentStatus() != ShopFulfillmentStatus.NEW
                    && order.getFulfillmentStatus() != ShopFulfillmentStatus.PREPARING) {
                throw new IllegalStateException(
                        "Cash tendered amount can only be changed while order is NEW or PREPARING");
            }
            ShopCashChange.validateForVenuePatch(order.getPaymentMethod(), body.getCashTenderedCents());
            order.setCashTenderedCents(body.getCashTenderedCents());
            order.setUpdatedAt(LocalDateTime.now());
        }

        if (body.getFulfillmentStatus() == ShopFulfillmentStatus.DELIVERED) {
            assertCashCreditSettled(order);
        }

        assertVenueCourierAssignment(order, city);

        return toVenueOrderDto(shopOrderRepository.save(order));
    }

    private void assertVenueCourierAssignment(ShopOrder order, String staffCity) {
        String courier = order.getAssignedCourierLogin();
        if (courier != null && !courier.isBlank() && !isAssignableCourier(courier, staffCity)) {
            throw new IllegalArgumentException(
                    "Courier is not active for this location or is not a courier: " + courier);
        }
        if (order.getFulfillmentStatus() == ShopFulfillmentStatus.OUT_FOR_DELIVERY) {
            if (courier == null || courier.isBlank()) {
                throw new IllegalStateException("Assign a courier before handing over for delivery");
            }
        }
    }

    private void tryPromoteToReadyWhenAllPacked(ShopOrder order, String actorLogin) {
        if (order.getFulfillmentStatus() != ShopFulfillmentStatus.PREPARING) {
            return;
        }
        if (!allLinesPacked(order)) {
            return;
        }
        shopOrderStateService.assertVenueTransition(ShopFulfillmentStatus.PREPARING, ShopFulfillmentStatus.READY_FOR_PICKUP);
        changeFulfillmentStatus(order, ShopFulfillmentStatus.READY_FOR_PICKUP, actorLogin);
    }

    private static boolean allLinesPacked(ShopOrder order) {
        List<ShopOrderLineItem> items = order.getItems();
        if (items == null || items.isEmpty()) {
            return false;
        }
        return items.stream().allMatch(ShopOrderLineItem::isPackedByVenue);
    }

    public List<ShopOrderDTO> listCourierOrders(String actorLogin, List<String> roles) {
        Sort sort = Sort.by(
                Sort.Order.asc("enteredOutForDeliveryAt"),
                Sort.Order.asc("createdAt"));
        if (isAdminLikeRole(roles)) {
            String city = shopStaffCityService.requireStaffCityId(actorLogin);
            return shopOrderRepository
                    .findByCityIdInAndFulfillmentStatusAndDraftNotTrue(
                            ShopCityAliases.aliasesForQuery(city),
                            ShopFulfillmentStatus.OUT_FOR_DELIVERY,
                            sort)
                    .stream()
                    .map(this::toVenueOrderDto)
                    .toList();
        }
        return shopOrderRepository
                .findByAssignedCourierLoginAndFulfillmentStatusOrderByCreatedAtAsc(
                        actorLogin,
                        ShopFulfillmentStatus.OUT_FOR_DELIVERY,
                        sort)
                .stream()
                .map(this::toVenueOrderDto)
                .toList();
    }

    @Transactional
    public ShopOrderDTO patchCourierOrder(
            String orderId,
            CourierPatchShopOrderDTO body,
            String actorLogin,
            List<String> roles) {
        ShopOrder order = shopOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!isAdminLikeRole(roles)) {
            if (order.getAssignedCourierLogin() == null || !order.getAssignedCourierLogin().equals(actorLogin)) {
                throw new IllegalStateException("Order is not assigned to you");
            }
        } else {
            String city = shopStaffCityService.requireStaffCityId(actorLogin);
            if (!ShopCityAliases.sameCity(city, order.getCityId())) {
                throw new IllegalStateException("Order is not in your city");
            }
        }
        if (body.getCashCreditReturned() != null) {
            applyCashCreditReturned(order, body.getCashCreditReturned(), actorLogin);
        }
        if (body.getFulfillmentStatus() != null) {
            if (body.getFulfillmentStatus() == ShopFulfillmentStatus.DELIVERED) {
                assertCashCreditSettled(order);
            }
            shopOrderStateService.assertCourierDeliveryTransition(order.getFulfillmentStatus(), body.getFulfillmentStatus());
            changeFulfillmentStatus(order, body.getFulfillmentStatus(), actorLogin);
        }
        if (Boolean.TRUE.equals(body.getMarkPaid())) {
            if (order.getFulfillmentStatus() != ShopFulfillmentStatus.DELIVERED) {
                throw new IllegalStateException("Confirm delivery (DELIVERED) before marking payment as paid");
            }
            shopOrderStateService.assertCourierMarkPaidCollectOnDelivery(order.getPaymentMethod(), order.getPaymentStatus());
            ShopPaymentStatus previousPayment = order.getPaymentStatus();
            order.setPaymentStatus(ShopPaymentStatus.PAID);
            shopOrderWorkflowRecorder.recordPaymentChanged(
                    order.getId(), previousPayment, ShopPaymentStatus.PAID, actorLogin);
        }
        if (Boolean.TRUE.equals(body.getMarkSurchargeCollected())) {
            if (order.getFulfillmentStatus() != ShopFulfillmentStatus.DELIVERED) {
                throw new IllegalStateException("Confirm delivery (DELIVERED) before marking surcharge collected");
            }
            assertCardSurchargeCollectible(order);
            long total = order.getTotals() != null ? order.getTotals().getTotalCents() : 0L;
            long cashRefunded = Math.max(0L, order.getCashRefundedToCustomerCents());
            long previousPaid = order.getPaidAmountCents();
            order.setPaidAmountCents(total + cashRefunded);
            order.setSurchargeCollectedAt(LocalDateTime.now());
            shopOrderWorkflowRecorder.recordFulfillmentPlanChanged(
                    order.getId(),
                    actorLogin,
                    "surcharge collected " + (total + cashRefunded - previousPaid) + " cents");
        }
        return ShopOrderDTO.fromEntity(shopOrderRepository.save(order), loadProductsForOrder(order));
    }

    private void assertCardSurchargeCollectible(ShopOrder order) {
        if (order.getPaymentMethod() != ShopPaymentMethod.CARD
                || order.getPaymentStatus() != ShopPaymentStatus.PAID) {
            throw new IllegalStateException("Surcharge collection applies only to paid card orders");
        }
        if (order.getSurchargeCollectedAt() != null) {
            throw new IllegalStateException("Surcharge was already collected for this order");
        }
        long total = order.getTotals() != null ? order.getTotals().getTotalCents() : 0L;
        long effectivePaid = ShopDeliveryFeeSettlement.effectivePaidCents(
                order.getPaidAmountCents(), order.getCashRefundedToCustomerCents());
        if (total <= effectivePaid) {
            throw new IllegalStateException("No surcharge is due for this order");
        }
    }

    private void applyCashCreditReturned(ShopOrder order, Boolean returned, String actorLogin) {
        if (returned == null) {
            return;
        }
        if (!isCardPaid(order)) {
            if (Boolean.TRUE.equals(returned)) {
                throw new IllegalStateException("Cash credit return applies only to paid card orders");
            }
            return;
        }
        long total = order.getTotals() != null ? order.getTotals().getTotalCents() : 0L;
        long paid = Math.max(0L, order.getPaidAmountCents());
        long refunded = Math.max(0L, order.getCashRefundedToCustomerCents());
        if (Boolean.TRUE.equals(returned)) {
            long due = ShopDeliveryFeeSettlement.cashCreditDueCents(paid, refunded, total);
            if (due <= 0L) {
                return;
            }
            order.setCashRefundedToCustomerCents(refunded + due);
            shopOrderWorkflowRecorder.recordFulfillmentPlanChanged(
                    order.getId(), actorLogin, "cash-credit-returned " + due);
            return;
        }
        if (order.getFulfillmentStatus() == ShopFulfillmentStatus.DELIVERED) {
            throw new IllegalStateException("Cash returned to the customer cannot be undone after handover");
        }
        if (refunded > 0L) {
            order.setCashRefundedToCustomerCents(0L);
            shopOrderWorkflowRecorder.recordFulfillmentPlanChanged(
                    order.getId(), actorLogin, "cash-credit-cleared " + refunded);
        }
    }

    private static void assertCashCreditSettled(ShopOrder order) {
        if (cashCreditDueCents(order) > 0L) {
            throw new IllegalStateException(
                    "Return unused delivery payment in cash before handing over the order");
        }
    }

    private static long cashCreditDueCents(ShopOrder order) {
        if (order.getPaymentMethod() != ShopPaymentMethod.CARD
                || order.getPaymentStatus() != ShopPaymentStatus.PAID) {
            return 0L;
        }
        long total = order.getTotals() != null ? order.getTotals().getTotalCents() : 0L;
        return ShopDeliveryFeeSettlement.cashCreditDueCents(
                order.getPaidAmountCents(), order.getCashRefundedToCustomerCents(), total);
    }

    @Transactional
    public void markPaidFromStripe(String orderId, String checkoutSessionId, String paymentIntentId) {
        if (orderId == null || orderId.isBlank()) {
            return;
        }
        String id = orderId.trim();

        ShopOrder order = shopOrderRepository.findById(id).orElse(null);
        if (order == null) {
            log.warn("Stripe webhook for unknown shop order {}", id);
            return;
        }
        if (order.getPaymentStatus() == ShopPaymentStatus.PAID && !order.isDraft()) {
            return;
        }
        if (order.getPaymentMethod() != ShopPaymentMethod.CARD) {
            logIgnoredShopWebhook(id, "order is not CARD");
            return;
        }

        boolean wasDraft = order.isDraft();
        ShopPaymentStatus previousPayment = order.getPaymentStatus();
        order.setDraft(false);
        order.setPaymentStatus(ShopPaymentStatus.PAID);
        order.setBookingStatus(BookingStatus.PAID);
        order.setPaidAmountCents(order.getTotals() != null ? order.getTotals().getTotalCents() : 0L);
        if (checkoutSessionId != null && !checkoutSessionId.isBlank()) {
            order.setStripeCheckoutSessionId(checkoutSessionId);
        }
        if (paymentIntentId != null && !paymentIntentId.isBlank()) {
            order.setStripePaymentIntentId(paymentIntentId);
        }
        if (wasDraft) {
            shopOrderWorkflowRecorder.recordOrderCreated(order.getId(), order.getCustomerUserLogin());
        }
        shopOrderWorkflowRecorder.recordPaymentChanged(
                order.getId(), previousPayment, ShopPaymentStatus.PAID, "stripe");

        if (!ShopFulfillmentChannel.orDelivery(order.getFulfillmentChannel()).isPickup()) {
            userDeliveryAddressBookService.recordAddressUsedForOrder(
                    order.getCustomerUserLogin(),
                    deliveryAddressFromSnapshot(order.getDeliveryAddress()));
        }
        syncCardOrderToIikoAfterPayment(order);
        shopOrderRepository.save(order);
        log.info("Shop order {} confirmed after Stripe payment", id);
    }

    @Transactional
    public void markPaidFromPaymentIntentMetadata(String orderId, String paymentIntentId) {
        if (orderId == null || orderId.isBlank()) {
            return;
        }
        markPaidFromStripe(orderId.trim(), null, paymentIntentId);
    }

    private void logIgnoredShopWebhook(String orderId, String reason) {
        log.warn("Ignoring shop Stripe webhook for order {}: {}", orderId, reason);
    }

    public Optional<ShopOrderDTO> findByCheckoutSessionId(String sessionId) {
        return shopOrderRepository.findByStripeCheckoutSessionId(sessionId)
                .map(o -> ShopOrderDTO.fromEntity(o, loadProductsForOrder(o)));
    }

    private void changeFulfillmentStatus(ShopOrder order, ShopFulfillmentStatus next, String actorLogin) {
        if (order.getFulfillmentStatus() == next) {
            return;
        }
        ShopFulfillmentStatus from = order.getFulfillmentStatus();
        LocalDateTime now = LocalDateTime.now();
        switch (next) {
            case PREPARING -> order.setEnteredPreparingAt(now);
            case READY_FOR_PICKUP -> order.setEnteredReadyForPickupAt(now);
            case OUT_FOR_DELIVERY -> order.setEnteredOutForDeliveryAt(now);
            case DELIVERED -> order.setEnteredDeliveredAt(now);
            case NEW, CANCELLED -> {
                /* no milestone stamp */
            }
        }
        order.setFulfillmentStatus(next);
        if (next != ShopFulfillmentStatus.CANCELLED) {
            shopOrderWorkflowRecorder.recordFulfillmentChanged(order.getId(), from, next, actorLogin);
        }
    }

    private void applyCancellation(ShopOrder order, VenuePatchShopOrderDTO body, String staffLogin) {
        shopOrderStateService.assertVenueCancelTransition(order.getFulfillmentStatus());
        if (body.getCancellationReasonType() == null) {
            throw new IllegalArgumentException("Cancellation reason type is required");
        }
        if (StringUtils.isBlank(body.getCancellationReasonDescription())) {
            throw new IllegalArgumentException("Cancellation description is required");
        }
        ShopFulfillmentStatus from = order.getFulfillmentStatus();
        String description = body.getCancellationReasonDescription().trim();
        order.setFulfillmentStatusBeforeCancellation(from);
        order.setCancellationReasonType(body.getCancellationReasonType());
        order.setCancellationReasonDescription(description);
        if (Boolean.TRUE.equals(body.getCustomerAtFault())) {
            java.util.Map<String, Object> params = order.getParameters() != null
                    ? new java.util.HashMap<>(order.getParameters())
                    : new java.util.HashMap<>();
            params.put("customerAtFault", true);
            order.setParameters(params);
        }
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelledByLogin(staffLogin);
        changeFulfillmentStatus(order, ShopFulfillmentStatus.CANCELLED, staffLogin);
        shopOrderWorkflowRecorder.recordCancelled(
                order.getId(), from, body.getCancellationReasonType(), description, staffLogin);
    }

    private void applyRestoreCancellation(ShopOrder order, ShopFulfillmentStatus target, String staffLogin) {
        shopOrderStateService.assertVenueRestoreCancellation(order.getFulfillmentStatus());
        shopOrderStateService.assertVenueRestoreToStatus(target);
        ShopOrderCancellationReasonType reasonType = order.getCancellationReasonType();
        String reasonDescription = order.getCancellationReasonDescription();
        String cancelledBy = order.getCancelledByLogin();
        ShopOrderRestoreSupport.applyRestoredOrderFields(order, target);
        order.setFulfillmentStatus(target);
        order.setFulfillmentStatusBeforeCancellation(null);
        order.setCancellationReasonType(null);
        order.setCancellationReasonDescription(null);
        order.setCancelledAt(null);
        order.setCancelledByLogin(null);
        if (order.getParameters() != null) {
            java.util.Map<String, Object> params = new java.util.HashMap<>(order.getParameters());
            params.remove("customerAtFault");
            order.setParameters(params.isEmpty() ? null : params);
        }
        shopOrderWorkflowRecorder.recordCancellationRestored(
                order.getId(), target, reasonType, reasonDescription, cancelledBy, staffLogin);
    }

    private static boolean isAdminLikeRole(List<String> roles) {
        return roles != null && roles.stream().anyMatch(r -> "ADMIN".equals(r) || "SUPERADMIN".equals(r));
    }

    private boolean isCashOnDeliveryAllowed(String customerLogin) {
        return shopOrderRepository.existsByCustomerUserLoginAndFulfillmentStatusAndDraftNotTrue(
                customerLogin,
                ShopFulfillmentStatus.DELIVERED);
    }

    private static String eligibilityBlockMessage(VenueCustomerOrderEligibility eligibility) {
        if (eligibility.getBlockReason() == VenueCustomerOrderBlockReason.UNPAID_DELIVERY_BAN) {
            int days = eligibility.getBanDaysLeft() != null ? eligibility.getBanDaysLeft() : 0;
            return "Cash or terminal on delivery is unavailable: a previous order was delivered without payment. "
                    + "Available again in " + days + " days.";
        }
        return "Cash or terminal on delivery is unavailable: you already have an active unpaid order.";
    }

    private void syncCardOrderToIikoAfterPayment(ShopOrder order) {
        if (order.getPaymentMethod() != ShopPaymentMethod.CARD) {
            return;
        }
        if (order.getIikoCorrelationId() != null || order.getIikoOrderId() != null) {
            return;
        }
        String login = order.getCustomerUserLogin();
        if (login == null || login.isBlank()) {
            return;
        }
        User user = userRepository.findById(login).orElse(null);
        if (user == null) {
            return;
        }
        shopIikoSyncService.syncCreatedOrder(order, user, loadProductsForOrder(order));
    }

    private static DeliveryAddressDTO deliveryAddressFromSnapshot(ShopDeliveryAddressSnapshot snapshot) {
        DeliveryAddressDTO dto = new DeliveryAddressDTO();
        if (snapshot == null) {
            return dto;
        }
        dto.setLine1(snapshot.getLine1());
        dto.setLine2(snapshot.getLine2());
        dto.setCity(snapshot.getCity());
        dto.setPostalCode(snapshot.getPostalCode());
        dto.setCountry(snapshot.getCountry());
        dto.setNote(snapshot.getNote());
        dto.setLatitude(snapshot.getLatitude());
        dto.setLongitude(snapshot.getLongitude());
        dto.setPlaceId(snapshot.getPlaceId());
        return dto;
    }

    private Map<String, ShopProduct> loadProductsForOrder(ShopOrder order) {
        Set<String> productIds = new LinkedHashSet<>();
        if (order.getItems() != null) {
            for (ShopOrderLineItem line : order.getItems()) {
                if (line.getProductId() != null) {
                    productIds.add(line.getProductId());
                }
                if (line.getSelectedOptions() != null) {
                    for (ShopOrderSelectedOptionSnapshot opt : line.getSelectedOptions()) {
                        if (opt.getOptionId() != null) {
                            productIds.add(opt.getOptionId());
                        }
                    }
                }
            }
        }
        Map<String, ShopProduct> productsById = new LinkedHashMap<>();
        if (!productIds.isEmpty()) {
            for (ShopProduct product : shopProductRepository.findByIdInAndActiveTrue(productIds)) {
                productsById.put(product.getId(), product);
            }
        }
        return productsById;
    }
}
