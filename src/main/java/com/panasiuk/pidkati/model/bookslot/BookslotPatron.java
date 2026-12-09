package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDateTime;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_patrons")
@CompoundIndex(name = "workspace_phone", def = "{ 'workspaceId': 1, 'phoneE164': 1 }", unique = true)
public class BookslotPatron {

    @Id
    private String id;

    private String workspaceId;
    private String givenName;
    private String familyName;
    private String phoneE164;
    private String email;
    private String note;
    /** Language the client speaks (app locale, e.g. uk, cs). */
    private String locale;
    /** When staff attested they have the client's permission to store details. */
    private Instant staffAttestedConsentAt;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;
}