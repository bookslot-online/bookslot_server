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
@Document("bookslot_security_audit")
public class BookslotSecurityAuditEvent {

    @Id
    private String id;

    private Instant at;
    private String actorLogin;
    private String clientIp;
    private String action;
    private String resourceType;
    private String resourceId;
    private String workspaceId;
    private String snapshotJson;
}
