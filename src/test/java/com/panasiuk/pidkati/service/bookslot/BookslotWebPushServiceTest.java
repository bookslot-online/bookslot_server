package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.config.bookslot.BookslotNotificationProperties;
import com.panasiuk.pidkati.dto.bookslot.PushSubscriptionDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPushSubscription;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotPushSubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotWebPushServiceTest {

    @Mock
    private BookslotPushSubscriptionRepository repository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private WebPushClient webPushClient;

    private final BookslotNotificationProperties properties = new BookslotNotificationProperties();
    private BookslotWebPushService service;

    @BeforeEach
    void setUp() {
        properties.getWebpush().setVapidPublicKey("public-key");
        properties.getWebpush().setVapidPrivateKey("private-key");
        properties.getWebpush().setSubject("mailto:noreply@bookslot.online");
        service = new BookslotWebPushService(repository, workspaceGuard, properties, webPushClient);
    }

    @Test
    void save_list_delete_roundTrip() {
        when(workspaceGuard.requireCurrentUser()).thenReturn(owner());
        when(repository.findByEndpoint("https://push.example/ep")).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> {
            BookslotPushSubscription saved = inv.getArgument(0);
            if (saved.getId() == null) {
                saved.setId("ps_1");
            }
            return saved;
        });
        when(repository.findByUserIdAndWorkspaceId("owner", "ws_1")).thenReturn(List.of(storedSub()));
        when(repository.findById("ps_1")).thenReturn(Optional.of(storedSub()));

        PushSubscriptionDto saved = service.save(new PushSubscriptionDto()
                .setWorkspaceId("ws_1")
                .setEndpoint("https://push.example/ep")
                .setP256dh("p256")
                .setAuth("auth"));
        assertTrue(saved.getId() != null && saved.getId().startsWith("ps_"));
        assertEquals("owner", saved.getUserId());
        verify(workspaceGuard).assertCanAccessWorkspace("ws_1");

        List<PushSubscriptionDto> listed = service.list("ws_1");
        assertEquals(1, listed.size());
        assertEquals("https://push.example/ep", listed.get(0).getEndpoint());

        service.delete("ps_1");
        verify(repository).delete(any(BookslotPushSubscription.class));
    }

    @Test
    void save_rejectsBlankKeys() {
        ResponseStatusException blankP256dh = assertThrows(ResponseStatusException.class, () -> service.save(
                new PushSubscriptionDto()
                        .setWorkspaceId("ws_1")
                        .setEndpoint("https://push.example/ep")
                        .setP256dh(" ")
                        .setAuth("auth")));
        assertEquals(HttpStatus.BAD_REQUEST, blankP256dh.getStatusCode());
        assertEquals("keys_required", blankP256dh.getReason());

        ResponseStatusException nullP256dh = assertThrows(ResponseStatusException.class, () -> service.save(
                new PushSubscriptionDto()
                        .setWorkspaceId("ws_1")
                        .setEndpoint("https://push.example/ep")
                        .setAuth("auth")));
        assertEquals(HttpStatus.BAD_REQUEST, nullP256dh.getStatusCode());
        assertEquals("keys_required", nullP256dh.getReason());

        ResponseStatusException blankAuth = assertThrows(ResponseStatusException.class, () -> service.save(
                new PushSubscriptionDto()
                        .setWorkspaceId("ws_1")
                        .setEndpoint("https://push.example/ep")
                        .setP256dh("p256")
                        .setAuth("")));
        assertEquals(HttpStatus.BAD_REQUEST, blankAuth.getStatusCode());
        assertEquals("keys_required", blankAuth.getReason());

        ResponseStatusException nullAuth = assertThrows(ResponseStatusException.class, () -> service.save(
                new PushSubscriptionDto()
                        .setWorkspaceId("ws_1")
                        .setEndpoint("https://push.example/ep")
                        .setP256dh("p256")));
        assertEquals(HttpStatus.BAD_REQUEST, nullAuth.getStatusCode());
        assertEquals("keys_required", nullAuth.getReason());

        verify(repository, never()).save(any());
    }

    @Test
    void save_keepsOtherDeviceSubscriptions() {
        when(workspaceGuard.requireCurrentUser()).thenReturn(owner());
        when(repository.findByEndpoint("https://web.push.apple.com/new")).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PushSubscriptionDto saved = service.save(new PushSubscriptionDto()
                .setWorkspaceId("ws_1")
                .setEndpoint("https://web.push.apple.com/new")
                .setP256dh("p2")
                .setAuth("a2"));

        assertTrue(saved.getId() != null && saved.getId().startsWith("ps_"));
        assertFalse("ps_1".equals(saved.getId()));
        assertEquals("https://web.push.apple.com/new", saved.getEndpoint());
        verify(repository, never()).delete(any());
    }

    @Test
    void hasActiveSubscription_trueAfterSave() {
        when(repository.existsByUserIdAndWorkspaceId("owner", "ws_1")).thenReturn(true);
        assertTrue(service.hasActiveSubscription("owner", "ws_1"));
    }

    @Test
    void sendNewBooking_usesStoredSubscriptionPayload() throws Exception {
        when(repository.findByWorkspaceId("ws_1")).thenReturn(List.of(storedSub()));
        when(webPushClient.send(eq("https://push.example/ep"), eq("p256"), eq("auth"), anyString())).thenReturn(201);

        assertTrue(service.sendNewBooking("owner", "ws_1", "New booking", "Anna", "http://localhost:3000/admin/calendar"));

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(webPushClient).send(eq("https://push.example/ep"), eq("p256"), eq("auth"), payload.capture());
        assertTrue(payload.getValue().contains("\"title\":\"New booking\""));
        assertTrue(payload.getValue().contains("\"body\":\"Anna\""));
        assertTrue(payload.getValue().contains("\"url\":\"http://localhost:3000/admin/calendar\""));
        assertTrue(payload.getValue().contains("\"tag\":\"bookslot-new-booking\""));
    }

    @Test
    void sendNewBooking_returnsFalseOnFailure() throws Exception {
        when(repository.findByWorkspaceId("ws_1")).thenReturn(List.of(storedSub()));
        when(webPushClient.send(anyString(), anyString(), anyString(), anyString())).thenReturn(500);

        assertFalse(service.sendNewBooking("owner", "ws_1", "t", "b", "u"));
    }

    @Test
    void sendNewBooking_doesNotThrow() throws Exception {
        when(repository.findByWorkspaceId(any())).thenThrow(new RuntimeException("mongo down"));

        boolean ok = assertDoesNotThrow(() -> service.sendNewBooking("owner", "ws_1", "t", "b", "u"));
        assertFalse(ok);
        verify(webPushClient, never()).send(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void sendNewBooking_returnsFalseWhenVapidKeysEmptyWithoutThrowing() throws Exception {
        properties.getWebpush().setVapidPublicKey("");
        properties.getWebpush().setVapidPrivateKey("");
        when(repository.existsByUserIdAndWorkspaceId("owner", "ws_1")).thenReturn(true);

        assertTrue(service.hasActiveSubscription("owner", "ws_1"));
        boolean ok = assertDoesNotThrow(() -> service.sendNewBooking("owner", "ws_1", "t", "b", "u"));
        assertFalse(ok);
        verify(webPushClient, never()).send(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void sendNewBooking_sendsToEveryDeviceSubscription() throws Exception {
        BookslotPushSubscription safari = storedSub();
        BookslotPushSubscription phone = storedSub()
                .setId("ps_2")
                .setEndpoint("https://web.push.apple.com/phone")
                .setCreatedAt(Instant.parse("2026-12-06T16:00:00Z"));
        when(repository.findByWorkspaceId("ws_1")).thenReturn(List.of(safari, phone));
        when(webPushClient.send(anyString(), anyString(), anyString(), anyString())).thenReturn(201);

        assertTrue(service.sendNewBooking("owner", "ws_1", "t", "b", "u"));
        verify(webPushClient).send(eq("https://push.example/ep"), eq("p256"), eq("auth"), anyString());
        verify(webPushClient).send(eq("https://web.push.apple.com/phone"), eq("p256"), eq("auth"), anyString());
    }

    @Test
    void sendNewBooking_removesStaleGoneSubscriptions() throws Exception {
        BookslotPushSubscription stale = storedSub();
        when(repository.findByWorkspaceId("ws_1")).thenReturn(List.of(stale));
        when(webPushClient.send(anyString(), anyString(), anyString(), anyString())).thenReturn(410);

        assertFalse(service.sendNewBooking("owner", "ws_1", "t", "b", "u"));
        verify(repository).delete(stale);
    }

    @Test
    void sendNewBooking_skipsBlankKeysWithoutDeletingOrSending() throws Exception {
        BookslotPushSubscription blankP256dh = storedSub().setP256dh(" ");
        BookslotPushSubscription blankAuth = storedSub()
                .setId("ps_2")
                .setEndpoint("https://push.example/ep2")
                .setAuth("");
        when(repository.findByWorkspaceId("ws_1")).thenReturn(List.of(blankP256dh, blankAuth));

        assertFalse(service.sendNewBooking("owner", "ws_1", "t", "b", "u"));
        verify(webPushClient, never()).send(anyString(), anyString(), anyString(), anyString());
        verify(repository, never()).delete(any());
    }

    @Test
    void sendNewBooking_doesNotDeleteOn400() throws Exception {
        BookslotPushSubscription subscription = storedSub();
        when(repository.findByWorkspaceId("ws_1")).thenReturn(List.of(subscription));
        when(webPushClient.send(anyString(), anyString(), anyString(), anyString())).thenReturn(400);

        assertFalse(service.sendNewBooking("owner", "ws_1", "t", "b", "u"));
        verify(repository, never()).delete(any());
    }

    private static User owner() {
        return new User().setLogin("owner");
    }

    private static BookslotPushSubscription storedSub() {
        return new BookslotPushSubscription()
                .setId("ps_1")
                .setUserId("owner")
                .setWorkspaceId("ws_1")
                .setEndpoint("https://push.example/ep")
                .setP256dh("p256")
                .setAuth("auth")
                .setCreatedAt(Instant.parse("2026-12-06T10:00:00Z"));
    }
}
