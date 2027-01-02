package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class CalendarConnectionDto {
    private String workspaceId;
    private boolean caldavConfigured;
    private String caldavUsername;
    private String caldavServerUrl;
    private int caldavTokenVersion;
    private String googleStatus;
    private String googleEmail;
    private String googleCalendarId;
    private String googleLastError;
}
