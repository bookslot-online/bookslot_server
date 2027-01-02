package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class CreateAdminReservationDto {
    private String workspaceId;
    private String treatmentId;
    private String patronId;
    private String startsAt;
    /** Slot length; when omitted or 0, treatment duration is used. */
    private Integer durationMinutes;
    private String optionId;
}
