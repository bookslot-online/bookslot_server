package com.panasiuk.pidkati.model.shop;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * Append-only audit entry for a {@link ShopVenueShift}. The full list of events is the source of truth for
 * shift history; the {@code members} list on the shift is a derived current-state view, so replacing a member
 * never erases their prior tenure.
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
public class ShopVenueShiftEvent {

    /** One of {@code "START"}, {@code "ADD"}, {@code "REMOVE"}, {@code "REPLACE"}, {@code "END"}. */
    private String type;

    /** Login of the affected member (null for START/END). */
    private String login;

    /** Role of the affected member. */
    private String role;

    private LocalDateTime at;

    /** Login of the actor who triggered the event. */
    private String byLogin;

    /** For REPLACE: login of the member that took over. */
    private String replacedByLogin;
}
