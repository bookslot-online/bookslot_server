package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_reservations")
@CompoundIndex(name = "workspace_startsAt", def = "{ 'workspaceId': 1, 'startsAt': 1 }")
public class BookslotReservation {

    @Id
    private String id;

    private long version;
    private String workspaceId;
    private String patronId;
    private String guestPhone;
    private String guestGivenName;
    private String guestFamilyName;
    /** Optional Instagram handle the guest left so the salon can write them there. */
    private String guestInstagramHandle;
    private String visitorLocale;
    private ReservationTreatmentSnapshot treatmentSnapshot;
    private List<BookingAnswer> bookingAnswers = new ArrayList<>();
    private Instant startsAt;
    private BookslotReservationStatus status = BookslotReservationStatus.PENDING;
    /** Set after an admin notify attempt so public bookings are not emailed/SMS'd twice. */
    private Instant adminNotifiedAt;
    /** Guest booking consent timestamp (ISO instant from the public request). */
    private Instant guestConsentAt;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;
}