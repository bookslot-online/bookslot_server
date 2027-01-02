package com.panasiuk.pidkati.model.users;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Represents an active user session.
 * Tracks device information, location, and activity timestamps.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Data
@Accessors(chain = true)
@Document(collection = "activeSessions")
@CompoundIndexes({
    @CompoundIndex(def = "{'userId': 1, 'deviceId': 1}", unique = true),
    @CompoundIndex(def = "{'userId': 1, 'lastActivity': -1}"),
    @CompoundIndex(def = "{'userId': 1, 'createdAt': -1}")
})
public class ActiveSession {

    @Id
    private String id;

    @NotBlank
    private String userId;

    @NotBlank
    private String deviceId;

    @NotBlank
    private String deviceInfo; // e.g., "Chrome 120 on Windows 10"

    private String userAgent;

    private String ipAddress;

    private String location; // e.g., "Kyiv, Ukraine" (optional, can be enriched later)

    @NotNull
    private LocalDateTime createdAt;

    @NotNull
    private LocalDateTime lastActivity;

    /**
     * Checks if session is considered active (not older than 30 days of inactivity).
     */
    public boolean isActive() {
        return lastActivity.isAfter(LocalDateTime.now().minusDays(30));
    }
}

