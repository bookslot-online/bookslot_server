package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class OnboardingPublishResponse {
    private String hostLabel;
    private String workspaceId;
    private boolean published;
}
