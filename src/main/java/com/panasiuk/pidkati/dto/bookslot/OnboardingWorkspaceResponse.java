package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class OnboardingWorkspaceResponse {
    private WorkspaceAdminDto workspace;
    private String accessToken;
}
