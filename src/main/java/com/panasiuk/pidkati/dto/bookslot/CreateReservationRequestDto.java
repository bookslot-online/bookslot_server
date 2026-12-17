package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class CreateReservationRequestDto {
    private String workspaceId;
    private String treatmentId;
    private String startsAt;
    private String guestGivenName;
    private String guestFamilyName;
    private String guestPhone;
    private String guestInstagramHandle;
    private String visitorLocale;
    private String guestConsentAt;
}