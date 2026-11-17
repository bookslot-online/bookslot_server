package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.HostLabelAvailabilityDto;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class BookslotHostLabelService {

    static final Set<String> RESERVED = Set.of(
            "www", "api", "admin", "app", "mail", "static", "assets",
            "auth", "onboarding", "localhost", "bookslot");

    private static final Pattern HOST_LABEL = Pattern.compile("^[a-z0-9]([a-z0-9-]*[a-z0-9])$");
    private static final int MIN_LEN = 3;
    private static final int MAX_LEN = 32;

    private final BookslotWorkspaceRepository workspaceRepository;

    public String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    public HostLabelAvailabilityDto availability(String raw) {
        String label = normalize(raw);
        if (!isValid(label)) {
            return new HostLabelAvailabilityDto().setAvailable(false).setReason("invalid");
        }
        if (RESERVED.contains(label)) {
            return new HostLabelAvailabilityDto().setAvailable(false).setReason("reserved");
        }
        if (workspaceRepository.existsByHostLabel(label)) {
            return new HostLabelAvailabilityDto().setAvailable(false).setReason("taken");
        }
        return new HostLabelAvailabilityDto().setAvailable(true).setReason("ok");
    }

    public boolean isValid(String normalized) {
        if (normalized == null) {
            return false;
        }
        int len = normalized.length();
        return len >= MIN_LEN && len <= MAX_LEN && HOST_LABEL.matcher(normalized).matches();
    }
}
