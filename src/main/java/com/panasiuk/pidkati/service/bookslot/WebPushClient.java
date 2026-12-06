package com.panasiuk.pidkati.service.bookslot;

/**
 * Delivers a Web Push payload to a browser push service. Implementations may throw; callers must catch.
 */
public interface WebPushClient {

    /**
     * @return HTTP status from the push service
     */
    int send(String endpoint, String p256dh, String auth, String payloadJson) throws Exception;
}
