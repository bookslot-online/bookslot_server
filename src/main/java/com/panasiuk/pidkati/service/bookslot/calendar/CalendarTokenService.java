package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Service
public class CalendarTokenService {

    private static final int TOKEN_BYTE_LENGTH = 32;
    private static final String DUMMY_TOKEN_PLAINTEXT = "caldav-dummy-token";

    private final PasswordEncoder passwordEncoder;
    private final BookslotCalendarConnectionRepository repository;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String dummyHash;

    public CalendarTokenService(
            PasswordEncoder passwordEncoder,
            BookslotCalendarConnectionRepository repository) {
        this.passwordEncoder = passwordEncoder;
        this.repository = repository;
        this.dummyHash = passwordEncoder.encode(DUMMY_TOKEN_PLAINTEXT);
    }

    public IssuedToken issue(String workspaceId) {
        String plaintext = generatePlaintext();
        BookslotCalendarConnection connection = repository.findById(workspaceId)
                .orElseGet(() -> new BookslotCalendarConnection().setWorkspaceId(workspaceId));
        int nextVersion = connection.getCaldavTokenVersion() + 1;
        connection.setCaldavTokenHash(passwordEncoder.encode(plaintext));
        connection.setCaldavTokenVersion(nextVersion);
        connection.setUpdatedAt(Instant.now());
        repository.save(connection);
        return new IssuedToken(plaintext, nextVersion);
    }

    public void clear(String workspaceId) {
        BookslotCalendarConnection connection = repository.findById(workspaceId).orElse(null);
        if (connection == null) {
            return;
        }
        connection.setCaldavTokenHash(null);
        connection.setUpdatedAt(Instant.now());
        repository.save(connection);
    }

    public boolean matches(String workspaceId, String plaintext) {
        if (StringUtils.isBlank(plaintext)) {
            return false;
        }
        return repository.findById(workspaceId)
                .map(BookslotCalendarConnection::getCaldavTokenHash)
                .filter(StringUtils::isNotBlank)
                .map(hash -> passwordEncoder.matches(plaintext, hash))
                .orElseGet(() -> {
                    passwordEncoder.matches(plaintext, dummyHash);
                    return false;
                });
    }

    private String generatePlaintext() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record IssuedToken(String plaintext, int tokenVersion) {
    }
}
