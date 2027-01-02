package com.panasiuk.pidkati.model.shop;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * A staff member currently (or previously) attached to a {@link ShopVenueShift}.
 * Tenure is bounded by {@link #addedAt} and {@link #removedAt}; {@code null} {@code removedAt} means still on shift.
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
public class ShopVenueShiftMember {

    private String login;
    private String firstName;
    private String lastName;

    /** One of {@code "COURIER"}, {@code "VENUE"}, {@code "KITCHEN"} — the role the member fills on this shift. */
    private String role;

    private LocalDateTime addedAt;

    /** When the member left the shift ({@code null} while still active). */
    private LocalDateTime removedAt;

    /** Login of the member that replaced this one, if any (set on replace). */
    private String replacedByLogin;
}
