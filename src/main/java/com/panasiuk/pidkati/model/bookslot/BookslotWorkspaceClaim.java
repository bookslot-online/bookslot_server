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
@ToString(exclude = "issuedToken")
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_workspace_claims")
public class BookslotWorkspaceClaim {

    @Id
    private String id;

    @Indexed
    private String workspaceId;

    @Indexed(unique = true)
    private String tokenHash;

    /** Live secret for admin recopy / storefront banner. Cleared when consumed. */
    private String issuedToken;

    private Instant expiresAt;
    private Instant consumedAt;
    private String provisionedByUserId;
}
