package com.panasiuk.pidkati.service.bookslot.calendar;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Component
public class GoogleCalendarWatchRenewJob {

    private final GoogleCalendarWatchService watchService;
    private final Clock clock;

    public GoogleCalendarWatchRenewJob(GoogleCalendarWatchService watchService, Clock clock) {
        this.watchService = watchService;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT6H")
    public void renewExpired() {
        watchService.renewExpired(clock);
    }
}
