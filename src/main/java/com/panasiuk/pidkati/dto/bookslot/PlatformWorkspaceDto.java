package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.Instant;

@Getter
@Setter
@Accessors(chain = true)
public class PlatformWorkspaceDto {
    private WorkspaceAdminDto workspace;
    private String claimStatus;
    private Instant claimedAt;
    private Instant tokenExpiresAt;
    private String token;
    private boolean tokenExpired;
}
