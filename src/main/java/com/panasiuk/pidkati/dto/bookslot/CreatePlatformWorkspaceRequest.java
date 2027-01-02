package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class CreatePlatformWorkspaceRequest {
    private String hostLabel;
    private String defaultCurrency;
    private String displayName;
    private String city;
}
