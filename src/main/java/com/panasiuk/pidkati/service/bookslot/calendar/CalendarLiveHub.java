package com.panasiuk.pidkati.service.bookslot.calendar;

import org.apache.commons.lang3.StringUtils;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class CalendarLiveHub {

    static final String EVENT_CALENDAR = "calendar";
    static final long TIMEOUT_MS = Duration.ofMinutes(5).toMillis();
    static final long HEARTBEAT_MS = 15_000L;

    private final ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(String workspaceId) {
        if (StringUtils.isBlank(workspaceId)) {
            SseEmitter emitter = new SseEmitter(0L);
            emitter.complete();
            return emitter;
        }
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        listeners(workspaceId).add(emitter);
        emitter.onCompletion(() -> remove(workspaceId, emitter));
        emitter.onTimeout(() -> remove(workspaceId, emitter));
        emitter.onError(error -> remove(workspaceId, emitter));
        return emitter;
    }

    public void notifyWorkspace(String workspaceId) {
        if (StringUtils.isBlank(workspaceId)) {
            return;
        }
        for (SseEmitter emitter : snapshot(workspaceId)) {
            sendCalendar(workspaceId, emitter);
        }
    }

    @Scheduled(fixedRate = HEARTBEAT_MS)
    void heartbeat() {
        for (String workspaceId : emitters.keySet()) {
            for (SseEmitter emitter : snapshot(workspaceId)) {
                sendComment(workspaceId, emitter, "ping");
            }
        }
    }

    int listenerCount(String workspaceId) {
        return snapshot(workspaceId).size();
    }

    private CopyOnWriteArrayList<SseEmitter> listeners(String workspaceId) {
        return emitters.computeIfAbsent(workspaceId, id -> new CopyOnWriteArrayList<>());
    }

    private List<SseEmitter> snapshot(String workspaceId) {
        CopyOnWriteArrayList<SseEmitter> list = emitters.get(workspaceId);
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return List.copyOf(list);
    }

    private void sendCalendar(String workspaceId, SseEmitter emitter) {
        try {
            emitter.send(SseEmitter.event().name(EVENT_CALENDAR).data("ok"));
        } catch (IOException | IllegalStateException e) {
            completeQuietly(emitter);
            remove(workspaceId, emitter);
        }
    }

    private void sendComment(String workspaceId, SseEmitter emitter, String comment) {
        try {
            emitter.send(SseEmitter.event().comment(comment));
        } catch (IOException | IllegalStateException e) {
            completeQuietly(emitter);
            remove(workspaceId, emitter);
        }
    }

    private void remove(String workspaceId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> list = emitters.get(workspaceId);
        if (list == null) {
            return;
        }
        list.remove(emitter);
        if (list.isEmpty()) {
            emitters.remove(workspaceId, list);
        }
    }

    private static void completeQuietly(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (RuntimeException ignored) {
            // already completed
        }
    }
}
