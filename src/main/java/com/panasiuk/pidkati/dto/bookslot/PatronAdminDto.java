package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPatron;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class PatronAdminDto {
    private String id;
    private String workspaceId;
    private String givenName;
    private String familyName;
    private String phoneE164;
    private String email;
    private String note;
    private String locale;
    private String staffAttestedConsentAt;
    private long visitCount;
    private String lastVisitAt;
    private String nextVisitAt;

    public static PatronAdminDto fromEntity(BookslotPatron p) {
        return new PatronAdminDto()
                .setId(p.getId())
                .setWorkspaceId(p.getWorkspaceId())
                .setGivenName(p.getGivenName())
                .setFamilyName(p.getFamilyName())
                .setPhoneE164(p.getPhoneE164())
                .setEmail(p.getEmail())
                .setNote(p.getNote())
                .setLocale(p.getLocale())
                .setStaffAttestedConsentAt(
                        p.getStaffAttestedConsentAt() == null ? null : p.getStaffAttestedConsentAt().toString());
    }

    public BookslotPatron toEntity() {
        return new BookslotPatron()
                .setId(id)
                .setWorkspaceId(workspaceId)
                .setGivenName(givenName)
                .setFamilyName(familyName)
                .setPhoneE164(phoneE164)
                .setEmail(email)
                .setNote(note)
                .setLocale(locale);
    }
}