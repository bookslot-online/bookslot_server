package com.panasiuk.pidkati.service.bookslot.billing;

import com.panasiuk.pidkati.config.bookslot.BookslotBillingProperties;
import com.panasiuk.pidkati.dto.bookslot.BookslotBillingDto;
import com.panasiuk.pidkati.model.bookslot.BookslotSubscription;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotSubscriptionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotBillingServiceTest {

    private static final Instant T0 = Instant.parse("2026-11-28T10:00:00Z");

    @Mock
    private BookslotSubscriptionRepository subscriptionRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotBillingCheckoutPort checkoutPort;

    private final Map<String, BookslotSubscription> store = new HashMap<>();
    private BookslotBillingProperties properties;
    private BookslotBillingService service;

    @BeforeEach
    void setUp() {
        properties = new BookslotBillingProperties();
        properties.setTrialDays(14);
        properties.setPastDueGraceDays(7);
        properties.setPaymentsEnabled(true);
        Clock clock = Clock.fixed(T0, ZoneOffset.UTC);
        service = new BookslotBillingService(
                subscriptionRepository, workspaceRepository, properties, clock, checkoutPort);
        lenient().when(subscriptionRepository.findByWorkspaceId(any())).thenAnswer(invocation ->
                Optional.ofNullable(store.get(invocation.getArgument(0))));
        lenient().when(subscriptionRepository.findByStripeCustomerId(any())).thenAnswer(invocation -> {
            String customerId = invocation.getArgument(0);
            if (customerId == null || customerId.toString().isBlank()) {
                return Optional.empty();
            }
            return store.values().stream()
                    .filter(s -> customerId.equals(s.getStripeCustomerId()))
                    .findFirst();
        });
        lenient().when(subscriptionRepository.findByStripeSubscriptionId(any())).thenAnswer(invocation -> {
            String subscriptionId = invocation.getArgument(0);
            if (subscriptionId == null || subscriptionId.toString().isBlank()) {
                return Optional.empty();
            }
            return store.values().stream()
                    .filter(s -> subscriptionId.equals(s.getStripeSubscriptionId()))
                    .findFirst();
        });
        lenient().when(subscriptionRepository.findByStripeCheckoutSessionId(any())).thenAnswer(invocation -> {
            String sessionId = invocation.getArgument(0);
            if (sessionId == null || sessionId.toString().isBlank()) {
                return Optional.empty();
            }
            return store.values().stream()
                    .filter(s -> sessionId.equals(s.getStripeCheckoutSessionId()))
                    .findFirst();
        });
        lenient().when(subscriptionRepository.save(any(BookslotSubscription.class))).thenAnswer(invocation -> {
            BookslotSubscription saved = invocation.getArgument(0);
            store.put(saved.getWorkspaceId(), saved);
            return saved;
        });
    }

    @Test
    void publishedWorkspaceWithoutSubscription_createsTrialEndingIn14Days() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setHostLabel("marianails")
                        .setPublished(true)
                        .setDefaultCurrency("CZK")));

        BookslotBillingDto dto = service.getOrCreateForWorkspace("ws_marianails");

        Instant expectedEnd = T0.plus(Duration.ofDays(BookslotBillingAccess.TRIAL_DAYS));
        assertEquals("ws_marianails", dto.getWorkspaceId());
        assertEquals(BookslotBillingStatus.TRIAL, dto.getStatus());
        assertEquals(BookslotBillingStatus.TRIAL, dto.getStoredStatus());
        assertTrue(dto.isBookingsEnabled());
        assertEquals(expectedEnd, dto.getTrialEndsAt());
        assertEquals(expectedEnd, store.get("ws_marianails").getTrialEndsAt());
        assertFalse(dto.isCheckoutConfigured());
    }

    @Test
    void secondGet_doesNotMoveTrialEndsAt() {
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setHostLabel("marianails")
                        .setPublished(true)));

        BookslotBillingDto first = service.getOrCreateForWorkspace("ws_marianails");
        BookslotBillingDto second = service.getOrCreateForWorkspace("ws_marianails");

        assertEquals(first.getTrialEndsAt(), second.getTrialEndsAt());
        assertEquals(T0.plus(Duration.ofDays(14)), second.getTrialEndsAt());
        verify(subscriptionRepository).save(any(BookslotSubscription.class));
    }

    @Test
    void unclaimedPublished_doesNotInsertTrialAndBookingsDisabled() {
        when(workspaceRepository.findById("ws_prospect")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_prospect")
                        .setHostLabel("marianails")
                        .setPublished(true)
                        .setClaimStatus("UNCLAIMED")));

        BookslotBillingDto dto = service.getOrCreateForWorkspace("ws_prospect");

        assertEquals(BookslotBillingStatus.NONE, dto.getStatus());
        assertFalse(dto.isBookingsEnabled());
        verify(subscriptionRepository, never()).save(any());
        service.startTrialIfAbsent(workspaceRepository.findById("ws_prospect").orElseThrow());
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void unpublishedWithoutSubscription_returnsNoneAndDoesNotSave() {
        when(workspaceRepository.findById("ws_draft")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_draft")
                        .setHostLabel("draft")
                        .setPublished(false)));

        BookslotBillingDto dto = service.getOrCreateForWorkspace("ws_draft");

        assertEquals(BookslotBillingStatus.NONE, dto.getStatus());
        assertEquals(BookslotBillingStatus.NONE, dto.getStoredStatus());
        assertFalse(dto.isBookingsEnabled());
        assertNull(dto.getTrialEndsAt());
        verify(subscriptionRepository, never()).save(any());
        assertTrue(store.isEmpty());
    }

    @Test
    void velvetnailsPublished_persistsCompedAndBookingsEnabled() {
        when(workspaceRepository.findById("ws_velvetnails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_velvetnails")
                        .setHostLabel("velvetnails")
                        .setPublished(true)));

        BookslotBillingDto dto = service.getOrCreateForWorkspace("ws_velvetnails");

        assertEquals(BookslotBillingStatus.COMPED, dto.getStatus());
        assertEquals(BookslotBillingStatus.COMPED, dto.getStoredStatus());
        assertTrue(dto.isBookingsEnabled());
        assertTrue(service.isCompedWorkspace("ws_velvetnails", "velvetnails"));
        assertEquals(BookslotBillingStatus.COMPED, store.get("ws_velvetnails").getStatus());
    }

    @Test
    void expiredTrial_effectiveUnpaidWithoutRewritingStoredStatus() {
        BookslotSubscription existing = new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.TRIAL)
                .setTrialEndsAt(T0.minusSeconds(1));
        store.put("ws_marianails", existing);
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setHostLabel("marianails")
                        .setPublished(true)));

        BookslotBillingDto dto = service.getOrCreateForWorkspace("ws_marianails");

        assertEquals(BookslotBillingStatus.UNPAID, dto.getStatus());
        assertEquals(BookslotBillingStatus.TRIAL, dto.getStoredStatus());
        assertFalse(dto.isBookingsEnabled());
        assertEquals(BookslotBillingStatus.TRIAL, store.get("ws_marianails").getStatus());
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void resolveWorkspaceId_ignoresMetadataWorkspaceId_usesMappedCustomer() {
        BookslotSubscription owner = new BookslotSubscription()
                .setWorkspaceId("ws_owner")
                .setStripeCustomerId("cus_owner");
        when(subscriptionRepository.findByStripeCustomerId("cus_owner")).thenReturn(Optional.of(owner));

        String resolved = service.resolveWorkspaceId("ws_victim", null, "cus_owner");

        assertEquals("ws_owner", resolved);
        verify(subscriptionRepository, never()).findByWorkspaceId(any());
    }

    @Test
    void applyFromStripe_firstCheckout_mapsBySessionId_notMetadataWorkspace() {
        stubPublishedWorkspace("ws_checkout", "checkouthost");
        store.put("ws_checkout", new BookslotSubscription()
                .setWorkspaceId("ws_checkout")
                .setStatus(BookslotBillingStatus.TRIAL)
                .setStripeCheckoutSessionId("cs_first"));
        store.put("ws_other", new BookslotSubscription()
                .setWorkspaceId("ws_other")
                .setStatus(BookslotBillingStatus.TRIAL));

        BookslotBillingDto dto = service.applyFromStripe(
                "ws_other",
                BookslotBillingStatus.ACTIVE,
                T0.plus(Duration.ofDays(30)),
                false,
                "cus_new",
                "sub_new",
                "cs_first");

        assertEquals("ws_checkout", dto.getWorkspaceId());
        assertEquals(BookslotBillingStatus.ACTIVE, store.get("ws_checkout").getStatus());
        assertEquals("cus_new", store.get("ws_checkout").getStripeCustomerId());
        assertEquals("sub_new", store.get("ws_checkout").getStripeSubscriptionId());
        assertEquals(BookslotBillingStatus.TRIAL, store.get("ws_other").getStatus());
        assertNull(store.get("ws_other").getStripeCustomerId());
        assertNull(store.get("ws_other").getStripeSubscriptionId());
    }

    @Test
    void applyFromStripe_wrongWorkspaceIdInMetadata_doesNotSwitchTenant() {
        stubPublishedWorkspace("ws_owner", "ownerhost");
        store.put("ws_owner", new BookslotSubscription()
                .setWorkspaceId("ws_owner")
                .setStatus(BookslotBillingStatus.TRIAL)
                .setStripeCustomerId("cus_owner")
                .setStripeSubscriptionId("sub_owner"));
        store.put("ws_victim", new BookslotSubscription()
                .setWorkspaceId("ws_victim")
                .setStatus(BookslotBillingStatus.TRIAL));
        when(subscriptionRepository.findByStripeCustomerId("cus_owner"))
                .thenReturn(Optional.of(store.get("ws_owner")));
        when(subscriptionRepository.findByStripeSubscriptionId("sub_owner"))
                .thenReturn(Optional.of(store.get("ws_owner")));

        BookslotBillingDto dto = service.applyFromStripe(
                "ws_victim",
                BookslotBillingStatus.ACTIVE,
                T0.plus(Duration.ofDays(30)),
                false,
                "cus_owner",
                "sub_owner");

        assertEquals("ws_owner", dto.getWorkspaceId());
        assertEquals(BookslotBillingStatus.ACTIVE, store.get("ws_owner").getStatus());
        assertEquals(BookslotBillingStatus.TRIAL, store.get("ws_victim").getStatus());
        assertNull(store.get("ws_victim").getStripeCustomerId());
    }

    @Test
    void applyFromStripe_doesNotAttachCustomerIdOwnedByOtherWorkspace() {
        stubPublishedWorkspace("ws_owner", "ownerhost");
        store.put("ws_owner", new BookslotSubscription()
                .setWorkspaceId("ws_owner")
                .setStatus(BookslotBillingStatus.ACTIVE)
                .setStripeCustomerId("cus_owner"));
        store.put("ws_other", new BookslotSubscription()
                .setWorkspaceId("ws_other")
                .setStatus(BookslotBillingStatus.TRIAL)
                .setStripeSubscriptionId("sub_other"));
        when(subscriptionRepository.findByStripeCustomerId("cus_owner"))
                .thenReturn(Optional.of(store.get("ws_owner")));
        when(subscriptionRepository.findByStripeSubscriptionId("sub_other"))
                .thenReturn(Optional.of(store.get("ws_other")));

        BookslotBillingDto dto = service.applyFromStripe(
                null,
                BookslotBillingStatus.ACTIVE,
                null,
                false,
                "cus_owner",
                "sub_other");

        assertEquals("ws_owner", dto.getWorkspaceId());
        assertNull(store.get("ws_other").getStripeCustomerId());
        assertEquals("cus_owner", store.get("ws_owner").getStripeCustomerId());
    }

    @Test
    void applyFromStripe_trialToActive_storesActiveAndEnablesBookings() {
        stubPublishedWorkspace("ws_marianails", "marianails");
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.TRIAL)
                .setTrialEndsAt(T0.plus(Duration.ofDays(14)))
                .setStripeCustomerId("cus_1")
                .setStripeSubscriptionId("sub_1"));

        BookslotBillingDto dto = service.applyFromStripe(
                "ws_marianails",
                BookslotBillingStatus.ACTIVE,
                T0.plus(Duration.ofDays(30)),
                false,
                "cus_1",
                "sub_1");

        assertEquals(BookslotBillingStatus.ACTIVE, dto.getStatus());
        assertEquals(BookslotBillingStatus.ACTIVE, dto.getStoredStatus());
        assertTrue(dto.isBookingsEnabled());
        BookslotSubscription saved = store.get("ws_marianails");
        assertEquals(BookslotBillingStatus.ACTIVE, saved.getStatus());
        assertEquals("cus_1", saved.getStripeCustomerId());
        assertEquals("sub_1", saved.getStripeSubscriptionId());
    }

    @Test
    void applyFromStripe_activePaymentFailed_setsPastDueWithBookingsAtT0() {
        stubPublishedWorkspace("ws_marianails", "marianails");
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.ACTIVE)
                .setStripeCustomerId("cus_1")
                .setStripeSubscriptionId("sub_1"));

        BookslotBillingDto dto = service.applyFromStripe(
                "ws_marianails",
                BookslotBillingStatus.PAST_DUE,
                null,
                false,
                "cus_1",
                "sub_1");

        assertEquals(BookslotBillingStatus.PAST_DUE, dto.getStatus());
        assertTrue(dto.isBookingsEnabled());
        assertEquals(T0, store.get("ws_marianails").getPastDueSince());
        assertEquals(BookslotBillingStatus.PAST_DUE, store.get("ws_marianails").getStatus());
    }

    @Test
    void applyFromStripe_invoicePaid_preservesCancelAtPeriodEnd() {
        Instant periodEnd = T0.plus(Duration.ofDays(20));
        stubPublishedWorkspace("ws_marianails", "marianails");
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.ACTIVE)
                .setCancelAtPeriodEnd(true)
                .setCurrentPeriodEnd(periodEnd)
                .setStripeCustomerId("cus_1")
                .setStripeSubscriptionId("sub_1"));

        BookslotBillingDto dto = service.applyFromStripe(
                "ws_marianails",
                BookslotBillingStatus.ACTIVE,
                null,
                null,
                "cus_1",
                "sub_1");

        assertEquals(BookslotBillingStatus.ACTIVE, dto.getStatus());
        assertTrue(dto.isCancelAtPeriodEnd());
        BookslotSubscription saved = store.get("ws_marianails");
        assertTrue(saved.isCancelAtPeriodEnd());
        assertEquals(periodEnd, saved.getCurrentPeriodEnd());
        assertNull(saved.getPastDueSince());
    }

    @Test
    void applyFromStripe_pastDueDeleted_cancelsAndDisablesBookings() {
        stubPublishedWorkspace("ws_marianails", "marianails");
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.PAST_DUE)
                .setPastDueSince(T0)
                .setStripeCustomerId("cus_1")
                .setStripeSubscriptionId("sub_1"));

        BookslotBillingDto dto = service.applyFromStripe(
                "ws_marianails",
                BookslotBillingStatus.CANCELED,
                null,
                true,
                "cus_1",
                "sub_1");

        assertEquals(BookslotBillingStatus.CANCELED, dto.getStatus());
        assertFalse(dto.isBookingsEnabled());
        assertEquals(BookslotBillingStatus.CANCELED, store.get("ws_marianails").getStatus());
        assertTrue(store.get("ws_marianails").isCancelAtPeriodEnd());
    }

    @Test
    void createCheckout_blankPriceId_returns503WithoutCallingPort() {
        stubPublishedWorkspace("ws_marianails", "marianails");
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.TRIAL)
                .setTrialEndsAt(T0.plus(Duration.ofDays(14))));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.createCheckout(
                        owner("ws_marianails"),
                        "http://localhost:3000/admin/billing?checkout=success",
                        "http://localhost:3000/admin/billing?checkout=cancel"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        assertEquals("checkout_not_configured", ex.getReason());
        verify(checkoutPort, never()).createSubscriptionCheckout(any(), any(), any(), any(), any(), any());
    }

    @Test
    void createCheckout_compedWorkspace_returns409WithoutCallingPort() {
        stubPublishedWorkspace("ws_velvetnails", "velvetnails");
        store.put("ws_velvetnails", new BookslotSubscription()
                .setWorkspaceId("ws_velvetnails")
                .setStatus(BookslotBillingStatus.COMPED));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.createCheckout(
                        owner("ws_velvetnails"),
                        "http://localhost:3000/admin/billing?checkout=success",
                        "http://localhost:3000/admin/billing?checkout=cancel"));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("comped_workspace", ex.getReason());
        verify(checkoutPort, never()).createSubscriptionCheckout(any(), any(), any(), any(), any(), any());
    }

    @Test
    void createPortal_missingCustomer_returns409WithoutCallingPort() {
        stubPublishedWorkspace("ws_marianails", "marianails");
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.TRIAL));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.createPortal(owner("ws_marianails"), "http://localhost:3000/admin/billing"));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("customer_missing", ex.getReason());
        verify(checkoutPort, never()).createPortal(any(), any());
    }

    @Test
    void createCheckout_rejectsDisallowedReturnUrl() {
        stubPublishedWorkspace("ws_marianails", "marianails");
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.TRIAL));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.createCheckout(
                        owner("ws_marianails"),
                        "https://evil.example/ok",
                        "http://localhost:3000/admin/billing?checkout=cancel"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("return_url_invalid", ex.getReason());
        verify(checkoutPort, never()).createSubscriptionCheckout(any(), any(), any(), any(), any(), any());
    }

    @Test
    void createCheckout_persistsStripeCustomerId_andPassesItOnRetry() {
        properties.getPriceIds().put("CZK", "price_czk_test");
        stubPublishedWorkspace("ws_marianails", "marianails");
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.TRIAL)
                .setTrialEndsAt(T0.plus(Duration.ofDays(14))));
        when(checkoutPort.createSubscriptionCheckout(any(), any(), any(), any(), any(), any()))
                .thenReturn(new BookslotBillingCheckoutPort.CheckoutSession(
                        "https://checkout.stripe.com/c/cs_test", "cs_test", "cus_from_session"));

        String url = service.createCheckout(
                owner("ws_marianails"),
                "http://localhost:3000/admin/billing?checkout=success",
                "http://localhost:3000/admin/billing?checkout=cancel");

        assertEquals("https://checkout.stripe.com/c/cs_test", url);
        assertEquals("cus_from_session", store.get("ws_marianails").getStripeCustomerId());

        service.createCheckout(
                owner("ws_marianails"),
                "http://localhost:3000/admin/billing?checkout=success",
                "http://localhost:3000/admin/billing?checkout=cancel");

        InOrder order = inOrder(checkoutPort);
        order.verify(checkoutPort).createSubscriptionCheckout(
                eq("ws_marianails"),
                eq("owner@example.com"),
                eq("price_czk_test"),
                eq("http://localhost:3000/admin/billing?checkout=success"),
                eq("http://localhost:3000/admin/billing?checkout=cancel"),
                isNull());
        order.verify(checkoutPort).createSubscriptionCheckout(
                eq("ws_marianails"),
                eq("owner@example.com"),
                eq("price_czk_test"),
                eq("http://localhost:3000/admin/billing?checkout=success"),
                eq("http://localhost:3000/admin/billing?checkout=cancel"),
                eq("cus_from_session"));
    }

    @Test
    void paymentsDisabledPublishedWorkspace_createsCompedWithoutTrial() {
        properties.setPaymentsEnabled(false);
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setHostLabel("marianails")
                        .setPublished(true)));

        BookslotBillingDto dto = service.getOrCreateForWorkspace("ws_marianails");

        assertEquals(BookslotBillingStatus.COMPED, dto.getStatus());
        assertEquals(BookslotBillingStatus.COMPED, dto.getStoredStatus());
        assertTrue(dto.isBookingsEnabled());
        assertFalse(dto.isPaymentsEnabled());
        assertFalse(dto.isCheckoutConfigured());
        assertNull(dto.getTrialEndsAt());
        assertEquals(BookslotBillingStatus.COMPED, store.get("ws_marianails").getStatus());
    }

    @Test
    void paymentsDisabled_expiredStoredTrial_surfacesCompedWithBookings() {
        properties.setPaymentsEnabled(false);
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.TRIAL)
                .setTrialEndsAt(T0.minusSeconds(1)));
        when(workspaceRepository.findById("ws_marianails")).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId("ws_marianails")
                        .setHostLabel("marianails")
                        .setPublished(true)));

        BookslotBillingDto dto = service.getOrCreateForWorkspace("ws_marianails");

        assertEquals(BookslotBillingStatus.COMPED, dto.getStatus());
        assertEquals(BookslotBillingStatus.TRIAL, dto.getStoredStatus());
        assertTrue(dto.isBookingsEnabled());
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void createCheckout_usesRequestedWorkspaceNotUserBinding() {
        properties.getPriceIds().put("CZK", "price_czk_test");
        stubPublishedWorkspace("ws_katka-nails-cz", "katka-nails-cz");
        store.put("ws_katka-nails-cz", new BookslotSubscription()
                .setWorkspaceId("ws_katka-nails-cz")
                .setStatus(BookslotBillingStatus.TRIAL)
                .setTrialEndsAt(T0.plus(Duration.ofDays(14))));
        when(checkoutPort.createSubscriptionCheckout(any(), any(), any(), any(), any(), any()))
                .thenReturn(new BookslotBillingCheckoutPort.CheckoutSession(
                        "https://checkout.stripe.com/c/cs_test", "cs_test", "cus_from_session"));
        User superadmin = new User().setLogin("super").setEmail("super@example.com");

        String url = service.createCheckout(
                superadmin,
                "ws_katka-nails-cz",
                "http://localhost:3000/admin/billing?checkout=success",
                "http://localhost:3000/admin/billing?checkout=cancel");

        assertEquals("https://checkout.stripe.com/c/cs_test", url);
        verify(checkoutPort).createSubscriptionCheckout(
                eq("ws_katka-nails-cz"),
                eq("super@example.com"),
                eq("price_czk_test"),
                eq("http://localhost:3000/admin/billing?checkout=success"),
                eq("http://localhost:3000/admin/billing?checkout=cancel"),
                isNull());
    }

    @Test
    void createCheckout_paymentsDisabled_returns503WithoutCallingPort() {
        properties.setPaymentsEnabled(false);
        stubPublishedWorkspace("ws_marianails", "marianails");
        store.put("ws_marianails", new BookslotSubscription()
                .setWorkspaceId("ws_marianails")
                .setStatus(BookslotBillingStatus.COMPED));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.createCheckout(
                        owner("ws_marianails"),
                        "http://localhost:3000/admin/billing?checkout=success",
                        "http://localhost:3000/admin/billing?checkout=cancel"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        assertEquals("payments_not_enabled", ex.getReason());
        verify(checkoutPort, never()).createSubscriptionCheckout(any(), any(), any(), any(), any(), any());
    }

    private void stubPublishedWorkspace(String id, String hostLabel) {
        lenient().when(workspaceRepository.findById(id)).thenReturn(Optional.of(
                new BookslotWorkspace()
                        .setId(id)
                        .setHostLabel(hostLabel)
                        .setPublished(true)
                        .setDefaultCurrency("CZK")));
    }

    private static User owner(String workspaceId) {
        return new User()
                .setLogin("owner")
                .setEmail("owner@example.com")
                .setParameters(Map.of("workspaceId", workspaceId));
    }
}
