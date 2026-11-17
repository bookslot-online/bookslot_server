package com.panasiuk.pidkati.model.shop;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A cashier shift at a venue, scoped to a single shop city (one active shift per city at a time).
 * <p>
 * The {@link #members} list holds the current state (active members have {@code removedAt == null}).
 * The {@link #events} list is append-only and preserves the full work history, so staff can be
 * replaced mid-shift without losing the original tenure.
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "shop_venue_shifts")
public class ShopVenueShift {

    @Id
    private String id;

    /**
     * Optimistic concurrency version to guard against concurrent cashier edits.
     */
    @Version
    private Long version;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    private String cityId;

    private String startedByLogin;
    private LocalDateTime startedAt;

    /** {@code null} while the shift is active. */
    private LocalDateTime endedAt;
    private String endedByLogin;

    private List<ShopVenueShiftMember> members = new ArrayList<>();

    private List<ShopVenueShiftEvent> events = new ArrayList<>();
}
