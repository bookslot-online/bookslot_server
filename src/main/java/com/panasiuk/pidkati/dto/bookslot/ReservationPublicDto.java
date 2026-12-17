package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookingAnswer;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class ReservationPublicDto {
    private String id;
    private String workspaceId;
    private String startsAt;
    private BookslotReservationStatus status;
    private String guestGivenName;
    private String guestFamilyName;
    private String guestPhone;
    private String guestInstagramHandle;
    private String visitorLocale;
    private ReservationTreatmentSnapshotPublicDto treatmentSnapshot;
    private List<BookingAnswer> bookingAnswers;

    public static ReservationPublicDto fromEntity(BookslotReservation r) {
        return new ReservationPublicDto()
                .setId(r.getId())
                .setWorkspaceId(r.getWorkspaceId())
                .setStartsAt(r.getStartsAt() != null ? r.getStartsAt().toString() : null)
                .setStatus(r.getStatus())
                .setGuestGivenName(r.getGuestGivenName())
                .setGuestFamilyName(r.getGuestFamilyName())
                .setGuestPhone(r.getGuestPhone())
                .setGuestInstagramHandle(r.getGuestInstagramHandle())
                .setVisitorLocale(r.getVisitorLocale())
                .setTreatmentSnapshot(ReservationTreatmentSnapshotPublicDto.fromEmbed(r.getTreatmentSnapshot()))
                .setBookingAnswers(r.getBookingAnswers() != null
                        ? new ArrayList<>(r.getBookingAnswers())
                        : new ArrayList<>());
    }
}