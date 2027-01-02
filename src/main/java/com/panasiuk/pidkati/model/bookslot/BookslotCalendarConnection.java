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
@ToString(exclude = {
        "caldavTokenHash",
        "googleRefreshTokenCipher",
        "googleOauthState",
        "googleSyncToken",
        "googleChannelTokenHash"
})
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_calendar_connections")
public class BookslotCalendarConnection {

    public static final String GOOGLE_STATUS_DISCONNECTED = "disconnected";
    public static final String GOOGLE_STATUS_CONNECTED = "connected";
    public static final String GOOGLE_STATUS_ERROR = "error";

    @Id
    private String workspaceId;

    private String caldavTokenHash;
    private int caldavTokenVersion;

    private String googleRefreshTokenCipher;
    private String googleCalendarId;
    private String googleEmail;
    private String googleStatus = GOOGLE_STATUS_DISCONNECTED;
    private String googleLastError;
    private String googleOauthState;
    private Instant googleOauthStateIssuedAt;
    private String googleSyncToken;
    @Indexed(unique = true, sparse = true)
    private String googleChannelId;
    private String googleResourceId;
    private String googleChannelTokenHash;
    private Instant googleChannelExpiration;

    private Instant updatedAt;
}
