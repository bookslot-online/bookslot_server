package com.panasiuk.pidkati.service.bookslot;

/**
 * Sends Web Push for new public bookings. Implementations must not throw to the reservation path.
 */
public interface BookslotPushSender {

    boolean hasActiveSubscription(String userId, String workspaceId);

    /**
     * @return {@code true} if at least one push was delivered
     */
    boolean sendNewBooking(String userId, String workspaceId, String title, String body, String calendarUrl);
}
