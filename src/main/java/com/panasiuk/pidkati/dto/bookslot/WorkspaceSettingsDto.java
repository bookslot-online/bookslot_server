package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceSettings;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class WorkspaceSettingsDto {
    private String workspaceId;
    private Integer bookingLeadDays;
    private Integer reminderHoursBefore;
    private Boolean allowGuestCancel;
    private Integer winBackDays;
    private Integer noShowFeePercent;
    private Integer pointsPerVisit;
    private List<BookslotWorkspaceSettings.EmbeddedVoucher> vouchers;
    private List<BookslotWorkspaceSettings.EmbeddedHotSlot> hotSlots;
    private List<BookslotWorkspaceSettings.EmbeddedNotificationLog> notificationLog;
    private Map<String, Boolean> channels;
    private Map<String, Boolean> integrations;

    public static WorkspaceSettingsDto fromEntity(BookslotWorkspaceSettings e) {
        return new WorkspaceSettingsDto()
                .setWorkspaceId(e.getWorkspaceId())
                .setBookingLeadDays(e.getBookingLeadDays())
                .setReminderHoursBefore(e.getReminderHoursBefore())
                .setAllowGuestCancel(e.getAllowGuestCancel())
                .setWinBackDays(e.getWinBackDays())
                .setNoShowFeePercent(e.getNoShowFeePercent())
                .setPointsPerVisit(e.getPointsPerVisit())
                .setVouchers(e.getVouchers())
                .setHotSlots(e.getHotSlots())
                .setNotificationLog(e.getNotificationLog())
                .setChannels(e.getChannels())
                .setIntegrations(e.getIntegrations());
    }
}