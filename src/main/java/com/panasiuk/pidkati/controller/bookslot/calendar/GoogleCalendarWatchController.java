package com.panasiuk.pidkati.controller.bookslot.calendar;

import com.panasiuk.pidkati.config.bookslot.BookslotNotifyExecutorConfig;
import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.service.bookslot.calendar.GoogleCalendarInboundSync;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bookslot/calendar/google/notifications")
public class GoogleCalendarWatchController {

    static final String HEADER_CHANNEL_ID = "X-Goog-Channel-ID";
    static final String HEADER_CHANNEL_TOKEN = "X-Goog-Channel-Token";
    static final String HEADER_RESOURCE_STATE = "X-Goog-Resource-State";
    static final String RESOURCE_STATE_SYNC = "sync";
    private static final String DUMMY_TOKEN_PLAINTEXT = "google-watch-dummy-token";

    private final BookslotCalendarConnectionRepository connectionRepository;
    private final PasswordEncoder passwordEncoder;
    private final GoogleCalendarInboundSync inboundSync;
    private final TaskExecutor bookingNotifyExecutor;
    private final String dummyHash;

    public GoogleCalendarWatchController(
            BookslotCalendarConnectionRepository connectionRepository,
            PasswordEncoder passwordEncoder,
            GoogleCalendarInboundSync inboundSync,
            @Qualifier(BookslotNotifyExecutorConfig.EXECUTOR_NAME) TaskExecutor bookingNotifyExecutor) {
        this.connectionRepository = connectionRepository;
        this.passwordEncoder = passwordEncoder;
        this.inboundSync = inboundSync;
        this.bookingNotifyExecutor = bookingNotifyExecutor;
        this.dummyHash = passwordEncoder.encode(DUMMY_TOKEN_PLAINTEXT);
    }

    @PostMapping
    public ResponseEntity<Void> notify(
            @RequestHeader(value = HEADER_CHANNEL_ID, required = false) String channelId,
            @RequestHeader(value = HEADER_CHANNEL_TOKEN, required = false) String token,
            @RequestHeader(value = HEADER_RESOURCE_STATE, required = false) String resourceState) {
        if (StringUtils.isBlank(channelId) || StringUtils.isBlank(token)) {
            passwordEncoder.matches(StringUtils.defaultString(token), dummyHash);
            return unauthorized();
        }
        BookslotCalendarConnection connection =
                connectionRepository.findByGoogleChannelId(channelId).orElse(null);
        String hash = connection == null
                ? dummyHash
                : StringUtils.defaultIfBlank(connection.getGoogleChannelTokenHash(), dummyHash);
        if (!passwordEncoder.matches(token, hash) || connection == null) {
            return unauthorized();
        }
        if (RESOURCE_STATE_SYNC.equalsIgnoreCase(resourceState)) {
            return ResponseEntity.ok().build();
        }
        String workspaceId = connection.getWorkspaceId();
        bookingNotifyExecutor.execute(() -> inboundSync.sync(workspaceId));
        return ResponseEntity.ok().build();
    }

    private static ResponseEntity<Void> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
}
