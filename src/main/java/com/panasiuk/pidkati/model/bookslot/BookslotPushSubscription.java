package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_push_subscriptions")
public class BookslotPushSubscription {

    @Id
    private String id;

    private String userId;
    private String workspaceId;

    @Indexed(unique = true)
    private String endpoint;

    private String p256dh;
    private String auth;
    private Instant createdAt;
}
