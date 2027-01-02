package com.panasiuk.pidkati.dto.users;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.panasiuk.pidkati.model.users.ActiveSession;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * DTO for active session information.
 */
@Data
@Accessors(chain = true)
public class ActiveSessionDTO {

    private String id;
    private String deviceId;
    private String deviceInfo;
    private String userAgent;
    private String ipAddress;
    private String location;
    private LocalDateTime createdAt;
    private LocalDateTime lastActivity;
    @JsonProperty("isCurrentSession")
    private boolean isCurrentSession; // true if this is the current device's session

    public static ActiveSessionDTO from(ActiveSession session, String currentDeviceId) {
        ActiveSessionDTO dto = new ActiveSessionDTO();
        dto.setId(session.getId());
        dto.setDeviceId(session.getDeviceId());
        dto.setDeviceInfo(session.getDeviceInfo());
        dto.setUserAgent(session.getUserAgent());
        dto.setIpAddress(session.getIpAddress());
        dto.setLocation(session.getLocation());
        dto.setCreatedAt(session.getCreatedAt());
        dto.setLastActivity(session.getLastActivity());
        dto.setCurrentSession(session.getDeviceId().equals(currentDeviceId));
        return dto;
    }
}

