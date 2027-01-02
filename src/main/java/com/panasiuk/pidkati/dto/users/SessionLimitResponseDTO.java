package com.panasiuk.pidkati.dto.users;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * DTO for response when session limit is exceeded.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class SessionLimitResponseDTO {

    private String error;
    private String message;
    private List<ActiveSessionDTO> activeSessions;
    private int maxSessions;
}
