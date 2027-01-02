package com.panasiuk.pidkati.dto.bookslot;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.panasiuk.pidkati.model.bookslot.BookslotPushSubscription;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.apache.commons.lang3.StringUtils;

import java.time.Instant;

@Getter
@Setter
@Accessors(chain = true)
@JsonIgnoreProperties(ignoreUnknown = true)
public class PushSubscriptionDto {
    private String id;
    private String userId;
    private String workspaceId;
    private String endpoint;
    private String p256dh;
    private String auth;
    private Instant createdAt;
    private Keys keys;

    public String resolvedP256dh() {
        if (StringUtils.isNotBlank(p256dh)) {
            return p256dh;
        }
        return keys == null ? null : keys.getP256dh();
    }

    public String resolvedAuth() {
        if (StringUtils.isNotBlank(auth)) {
            return auth;
        }
        return keys == null ? null : keys.getAuth();
    }

    public static PushSubscriptionDto fromEntity(BookslotPushSubscription entity) {
        return new PushSubscriptionDto()
                .setId(entity.getId())
                .setUserId(entity.getUserId())
                .setWorkspaceId(entity.getWorkspaceId())
                .setEndpoint(entity.getEndpoint())
                .setP256dh(entity.getP256dh())
                .setAuth(entity.getAuth())
                .setCreatedAt(entity.getCreatedAt());
    }

    @Getter
    @Setter
    @Accessors(chain = true)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Keys {
        private String p256dh;
        private String auth;
    }
}
