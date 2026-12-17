package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.WorkspaceSettingsDto;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceSettings;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotWorkspaceSettingsService {

    private final BookslotWorkspaceSettingsRepository repository;
    private final BookslotWorkspaceGuard workspaceGuard;

    public WorkspaceSettingsDto getOrCreate(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspaceSettings settings = repository.findById(workspaceId).orElseGet(() -> {
            BookslotWorkspaceSettings created = new BookslotWorkspaceSettings().setWorkspaceId(workspaceId);
            return repository.save(created);
        });
        return WorkspaceSettingsDto.fromEntity(settings);
    }

    public WorkspaceSettingsDto patch(String workspaceId, WorkspaceSettingsDto patch) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspaceSettings settings = repository.findById(workspaceId)
                .orElseGet(() -> new BookslotWorkspaceSettings().setWorkspaceId(workspaceId));
        if (patch.getBookingLeadDays() != null) {
            settings.setBookingLeadDays(BookslotWorkspaceSettings.resolveLeadDays(patch.getBookingLeadDays()));
        }
        if (patch.getReminderHoursBefore() != null) settings.setReminderHoursBefore(patch.getReminderHoursBefore());
        if (patch.getAllowGuestCancel() != null) settings.setAllowGuestCancel(patch.getAllowGuestCancel());
        if (patch.getWinBackDays() != null) settings.setWinBackDays(patch.getWinBackDays());
        if (patch.getNoShowFeePercent() != null) settings.setNoShowFeePercent(patch.getNoShowFeePercent());
        if (patch.getPointsPerVisit() != null) settings.setPointsPerVisit(patch.getPointsPerVisit());
        if (patch.getVouchers() != null) settings.setVouchers(patch.getVouchers());
        if (patch.getHotSlots() != null) settings.setHotSlots(patch.getHotSlots());
        if (patch.getNotificationLog() != null) settings.setNotificationLog(patch.getNotificationLog());
        if (patch.getChannels() != null) settings.setChannels(patch.getChannels());
        if (patch.getIntegrations() != null) settings.setIntegrations(patch.getIntegrations());
        return WorkspaceSettingsDto.fromEntity(repository.save(settings));
    }

    public WorkspaceSettingsDto appendMockNotification(String workspaceId, String channel, String message) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspaceSettings settings = repository.findById(workspaceId)
                .orElseGet(() -> new BookslotWorkspaceSettings().setWorkspaceId(workspaceId));
        var entry = new BookslotWorkspaceSettings.EmbeddedNotificationLog()
                .setId(UUID.randomUUID().toString())
                .setChannel(channel)
                .setMessage(message)
                .setAt(java.time.Instant.now().toString());
        var log = new java.util.ArrayList<>(settings.getNotificationLog());
        log.add(entry);
        if (log.size() > 50) {
            log = new java.util.ArrayList<>(log.subList(log.size() - 50, log.size()));
        }
        settings.setNotificationLog(log);
        return WorkspaceSettingsDto.fromEntity(repository.save(settings));
    }
}