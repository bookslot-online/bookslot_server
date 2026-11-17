package com.panasiuk.pidkati.repository.shop;

import com.panasiuk.pidkati.model.shop.BookingStatus;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopOrderRepository extends MongoRepository<ShopOrder, String> {

    List<ShopOrder> findByCustomerUserLoginOrderByCreatedAtDesc(String login, Sort sort);

    @Query("{ 'customerUserLogin': ?0, 'draft': { $ne: true } }")
    List<ShopOrder> findByCustomerUserLoginAndDraftNotTrueOrderByCreatedAtDesc(String customerUserLogin, Sort sort);

    @Query("{ 'cityId': { $in: ?0 }, 'draft': { $ne: true } }")
    List<ShopOrder> findByCityIdInAndDraftNotTrueOrderByCreatedAtDesc(Collection<String> cityIds, Sort sort);

    @Query(value = "{ 'customerUserLogin': ?0, 'fulfillmentStatus': ?1, 'draft': { $ne: true } }", exists = true)
    boolean existsByCustomerUserLoginAndFulfillmentStatusAndDraftNotTrue(
            String customerUserLogin,
            ShopFulfillmentStatus fulfillmentStatus);

    long deleteByCustomerUserLogin(String customerUserLogin);

    List<ShopOrder> findByCityIdOrderByCreatedAtDesc(String cityId, Sort sort);

    List<ShopOrder> findByCityIdInOrderByCreatedAtDesc(Collection<String> cityIds, Sort sort);

    List<ShopOrder> findByAssignedCourierLoginAndFulfillmentStatusOrderByCreatedAtAsc(
            String courierLogin,
            ShopFulfillmentStatus status,
            Sort sort);

    @Query("{ 'cityId': { $in: ?0 }, 'fulfillmentStatus': ?1, 'draft': { $ne: true } }")
    List<ShopOrder> findByCityIdInAndFulfillmentStatusAndDraftNotTrue(
            Collection<String> cityIds,
            ShopFulfillmentStatus fulfillmentStatus,
            Sort sort);

    Optional<ShopOrder> findByStripePaymentIntentId(String stripePaymentIntentId);

    Optional<ShopOrder> findByStripeCheckoutSessionId(String stripeCheckoutSessionId);

    Optional<ShopOrder> findFirstByCustomerUserLoginAndBookingStatusAndExpiresAtAfterOrderByCreatedAtDesc(
            String customerUserLogin,
            BookingStatus bookingStatus,
            LocalDateTime expiresAt);

    List<ShopOrder> findByBookingStatusAndExpiresAtLessThanEqual(
            BookingStatus bookingStatus,
            LocalDateTime cutoff);

    @Query(value = "{ 'customerUserLogin': ?0, 'items.productId': ?1 }", exists = true)
    boolean existsByCustomerUserLoginAndItemsProductId(String customerUserLogin, String productId);

    @Query(value = "{ 'customerUserLogin': { $in: ?0 }, 'items.productId': ?1 }", fields = "{ 'customerUserLogin': 1 }")
    List<ShopOrder> findByCustomerUserLoginInAndItemsProductId(Collection<String> customerUserLogins, String productId);

    /** Delivered orders completed in [from, to] — uses transition stamp when present, else legacy updatedAt. */
    @Query("{ $or: [ " +
            "{ 'enteredDeliveredAt': { $gte: ?0, $lte: ?1 } }, " +
            "{ 'fulfillmentStatus': 'DELIVERED', 'enteredDeliveredAt': null, 'updatedAt': { $gte: ?0, $lte: ?1 } } " +
            "] }")
    List<ShopOrder> findDeliveredCompletedInPeriod(LocalDateTime from, LocalDateTime to);

    /**
     * Orders whose kitchen stages fall in [from, to] — used for cook attribution by shift tenure
     * (date cut is the stage timestamp, not delivery time).
     */
    @Query("{ $or: [ " +
            "{ 'enteredPreparingAt': { $gte: ?0, $lte: ?1 } }, " +
            "{ 'enteredReadyForPickupAt': { $gte: ?0, $lte: ?1 } } " +
            "] }")
    List<ShopOrder> findWithKitchenStagesInPeriod(LocalDateTime from, LocalDateTime to);

    /** Orders cancelled in [from, to] — by cancellation timestamp. */
    @Query("{ 'fulfillmentStatus': 'CANCELLED', 'cancelledAt': { $gte: ?0, $lte: ?1 } }")
    List<ShopOrder> findCancelledInPeriod(LocalDateTime from, LocalDateTime to);

    /** Non-draft orders created in [from, to] — by creation timestamp. */
    @Query("{ 'draft': { $ne: true }, 'createdAt': { $gte: ?0, $lte: ?1 } }")
    List<ShopOrder> findCreatedInPeriod(LocalDateTime from, LocalDateTime to);

    @Query(value = "{ 'guestCustomerPhone': ?0, 'fulfillmentStatus': 'CANCELLED', "
            + "'cancellationReasonType': 'PAYMENT_ISSUE', 'draft': { $ne: true } }", exists = true)
    boolean existsPaymentIssueCancellationForGuestPhone(String guestCustomerPhone);

    @Query(value = "{ 'customerUserLogin': ?0, 'fulfillmentStatus': 'CANCELLED', "
            + "'cancellationReasonType': 'PAYMENT_ISSUE', 'draft': { $ne: true } }", exists = true)
    boolean existsPaymentIssueCancellationForCustomerLogin(String customerUserLogin);

    @Query(value = "{ 'guestCustomerPhone': ?0, 'fulfillmentStatus': 'DELIVERED', 'paymentStatus': 'UNPAID', "
            + "'paymentMethod': { $in: ['CASH_ON_DELIVERY', 'TERMINAL_ON_DELIVERY'] }, 'draft': { $ne: true } }",
            exists = true)
    boolean existsDeliveredUnpaidCollectOnDeliveryForGuestPhone(String guestCustomerPhone);

    @Query(value = "{ 'customerUserLogin': ?0, 'fulfillmentStatus': 'DELIVERED', 'paymentStatus': 'UNPAID', "
            + "'paymentMethod': { $in: ['CASH_ON_DELIVERY', 'TERMINAL_ON_DELIVERY'] }, 'draft': { $ne: true } }",
            exists = true)
    boolean existsDeliveredUnpaidCollectOnDeliveryForCustomerLogin(String customerUserLogin);

    // --- Collect-on-delivery abuse limits (2026-08-06) ---

    /** Delivered-unpaid collect-on-delivery orders for a guest phone, projected to updatedAt only. */
    @Query(value = "{ 'guestCustomerPhone': ?0, 'fulfillmentStatus': 'DELIVERED', 'paymentStatus': 'UNPAID', "
            + "'paymentMethod': { $in: ['CASH_ON_DELIVERY', 'TERMINAL_ON_DELIVERY'] }, 'draft': { $ne: true } }",
            fields = "{ 'updatedAt': 1 }", sort = "{ 'updatedAt': -1 }")
    List<ShopOrder> findDeliveredUnpaidCollectOnDeliveryForGuestPhone(String guestCustomerPhone);

    /** Delivered-unpaid collect-on-delivery orders for a customer login, projected to updatedAt only. */
    @Query(value = "{ 'customerUserLogin': ?0, 'fulfillmentStatus': 'DELIVERED', 'paymentStatus': 'UNPAID', "
            + "'paymentMethod': { $in: ['CASH_ON_DELIVERY', 'TERMINAL_ON_DELIVERY'] }, 'draft': { $ne: true } }",
            fields = "{ 'updatedAt': 1 }", sort = "{ 'updatedAt': -1 }")
    List<ShopOrder> findDeliveredUnpaidCollectOnDeliveryForCustomerLogin(String customerUserLogin);

    /** Active (not delivered, not cancelled) unpaid collect-on-delivery orders for a guest phone, created since the cutoff. */
    @Query(value = "{ 'guestCustomerPhone': ?0, 'paymentStatus': 'UNPAID', "
            + "'fulfillmentStatus': { $nin: ['DELIVERED', 'CANCELLED'] }, "
            + "'paymentMethod': { $in: ['CASH_ON_DELIVERY', 'TERMINAL_ON_DELIVERY'] }, "
            + "'draft': { $ne: true }, 'createdAt': { $gte: ?1 } }", count = true)
    long countActiveUnpaidCollectOnDeliveryForGuestPhone(String guestCustomerPhone, LocalDateTime createdAfter);

    /** Active (not delivered, not cancelled) unpaid collect-on-delivery orders for a customer login, created since the cutoff. */
    @Query(value = "{ 'customerUserLogin': ?0, 'paymentStatus': 'UNPAID', "
            + "'fulfillmentStatus': { $nin: ['DELIVERED', 'CANCELLED'] }, "
            + "'paymentMethod': { $in: ['CASH_ON_DELIVERY', 'TERMINAL_ON_DELIVERY'] }, "
            + "'draft': { $ne: true }, 'createdAt': { $gte: ?1 } }", count = true)
    long countActiveUnpaidCollectOnDeliveryForCustomerLogin(String customerUserLogin, LocalDateTime createdAfter);

    /** Delivered and paid orders (any payment method) for a guest phone, created since the cutoff — reputation that sets the outstanding cap. */
    @Query(value = "{ 'guestCustomerPhone': ?0, 'fulfillmentStatus': 'DELIVERED', 'paymentStatus': 'PAID', "
            + "'draft': { $ne: true }, 'createdAt': { $gte: ?1 } }", count = true)
    long countDeliveredPaidSinceForGuestPhone(String guestCustomerPhone, LocalDateTime createdAfter);

    /** Delivered and paid orders (any payment method) for a customer login, created since the cutoff — reputation that sets the outstanding cap. */
    @Query(value = "{ 'customerUserLogin': ?0, 'fulfillmentStatus': 'DELIVERED', 'paymentStatus': 'PAID', "
            + "'draft': { $ne: true }, 'createdAt': { $gte: ?1 } }", count = true)
    long countDeliveredPaidSinceForCustomerLogin(String customerUserLogin, LocalDateTime createdAfter);

    /**
     * Collect-on-delivery orders cancelled and flagged as the customer's fault (parameters.customerAtFault),
     * still unpaid — candidate "loss" cancellations that feed the same abuse sanctions as delivered-unpaid.
     * Returned with status-before-cancellation and packed-line info so the service can apply the
     * out-for-delivery / preparing-with-packed-lines rule.
     */
    @Query(value = "{ 'guestCustomerPhone': ?0, 'fulfillmentStatus': 'CANCELLED', 'paymentStatus': 'UNPAID', "
            + "'paymentMethod': { $in: ['CASH_ON_DELIVERY', 'TERMINAL_ON_DELIVERY'] }, "
            + "'parameters.customerAtFault': true, 'draft': { $ne: true } }")
    List<ShopOrder> findCustomerFaultLossCancellationsForGuestPhone(String guestCustomerPhone);

    @Query(value = "{ 'customerUserLogin': ?0, 'fulfillmentStatus': 'CANCELLED', 'paymentStatus': 'UNPAID', "
            + "'paymentMethod': { $in: ['CASH_ON_DELIVERY', 'TERMINAL_ON_DELIVERY'] }, "
            + "'parameters.customerAtFault': true, 'draft': { $ne: true } }")
    List<ShopOrder> findCustomerFaultLossCancellationsForCustomerLogin(String customerUserLogin);
}
