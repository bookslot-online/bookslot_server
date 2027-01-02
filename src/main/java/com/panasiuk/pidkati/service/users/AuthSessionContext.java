package com.panasiuk.pidkati.service.users;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class AuthSessionContext {

    private String deviceId;
    private String deviceInfo;
    private String userAgent;
    private String ipAddress;
}
