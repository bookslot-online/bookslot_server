package com.panasiuk.pidkati.service.bookslot;

import org.springframework.stereotype.Component;

/** Placeholder until Web Push subscriptions are wired. Reports no subscriptions so SMS policy still applies. */
@Component
public class StubBookslotPushSender implements BookslotPushSender {

    @Override
    public boolean hasActiveSubscription(String userId, String workspaceId) {
        return false;
    }

    @Override
    public boolean sendNewBooking(String userId, String workspaceId, String title, String body, String calendarUrl) {
        return false;
    }
}
