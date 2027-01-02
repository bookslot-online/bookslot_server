package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_privacy_deletion_requests")
public class BookslotPrivacyDeletionRequest {

    @Id
    private String id;

    private String hostLabel;
    private String phone;
    private String name;
    private String message;
    private String clientIp;
    private Instant createdAt;
}
