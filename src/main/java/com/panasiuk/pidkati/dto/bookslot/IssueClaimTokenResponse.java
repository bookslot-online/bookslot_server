package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.Instant;

@Getter
@Setter
@Accessors(chain = true)
public class IssueClaimTokenResponse {
    private String token;
    private Instant expiresAt;
    private String workspaceId;
    private String hostLabel;
}
