package com.panasiuk.pidkati.service.bookslot.billing;

import com.panasiuk.pidkati.config.bookslot.BookslotBillingProperties;
import com.panasiuk.pidkati.dto.bookslot.BookslotBillingDto;
import com.panasiuk.pidkati.model.bookslot.BookslotSubscription;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotSubscriptionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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

    private final Map<String, BookslotSubscription> store = new HashMap<>();
    private BookslotBillingService service;

    @BeforeEach
    void setUp() {
        BookslotBillingProperties properties = new BookslotBillingProperties();
        properties.setTrialDays(14);
        properties.setPastDueGraceDays(7);
        Clock clock = Clock.fixed(T0, ZoneOffset.UTC);
        service = new BookslotBillingService(subscriptionRepository, workspaceRepository, properties, clock);
        lenient().when(subscriptionRepository.findByWorkspaceId(any())).thenAnswer(invocation ->
                Optional.ofNullable(store.get(invocation.getArgument(0))));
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
}
