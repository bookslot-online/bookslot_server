package com.panasiuk.pidkati.common.utils;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Utility class for date and time conversion operations.
 * <p>
 * This class provides methods to convert between Unix timestamps (seconds since epoch)
 * and LocalDateTime objects, using the system default time zone.
 * </p>
 * 
 * <p>
 * <strong>Thread Safety:</strong> This class is thread-safe as it contains
 * only stateless methods.
 * </p>
 * 
 * @author Denys Panasiuk
 * @since 1.0
 */
@Component
public class DateTimeConverter {

    /**
     * Converts a Unix timestamp (seconds since epoch) to a LocalDateTime.
     * 
     * <p>
     * The conversion uses the system default time zone. If the timestamp is null,
     * the method returns null.
     * </p>
     * 
     * @param timestamp the Unix timestamp in seconds, can be null
     * @return the corresponding LocalDateTime, or null if timestamp is null
     */
    public LocalDateTime toLocalDateTime(Long timestamp) {
        if (timestamp == null) {
            return null;
        }
        return LocalDateTime.ofInstant(
            Instant.ofEpochSecond(timestamp),
            ZoneId.systemDefault()
        );
    }

    /**
     * Converts a LocalDateTime to a Unix timestamp (seconds since epoch).
     * 
     * <p>
     * The conversion uses the system default time zone. If the LocalDateTime is null,
     * the method returns null.
     * </p>
     * 
     * @param dateTime the LocalDateTime to convert, can be null
     * @return the Unix timestamp in seconds, or null if dateTime is null
     */
    public Long toUnixTimestamp(LocalDateTime dateTime) {
        if (dateTime == null) {
            return null;
        }
        return dateTime.atZone(ZoneId.systemDefault())
            .toEpochSecond();
    }
}

