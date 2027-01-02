package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.EmailIdentity;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserEmailLookup {

    private final UserRepository userRepository;

    public Optional<User> findAccount(String rawEmail) {
        if (StringUtils.isBlank(rawEmail)) {
            return Optional.empty();
        }
        try {
            String canonical = EmailIdentity.canonicalize(rawEmail);
            Optional<User> byCanonical = userRepository.findByCanonicalEmail(canonical);
            if (byCanonical.isPresent()) {
                return byCanonical;
            }
            Optional<User> byStoredCanonical = userRepository.findByEmail(canonical);
            if (byStoredCanonical.isPresent()) {
                return byStoredCanonical;
            }
            String rawLower = rawEmail.trim().toLowerCase(Locale.ROOT);
            if (!rawLower.equals(canonical)) {
                return userRepository.findByEmail(rawLower);
            }
            return Optional.empty();
        } catch (IllegalArgumentException ex) {
            String rawLower = rawEmail.trim().toLowerCase(Locale.ROOT);
            if (rawLower.isEmpty()) {
                return Optional.empty();
            }
            return userRepository.findByEmail(rawLower);
        }
    }

    public boolean taken(String rawEmail) {
        return findAccount(rawEmail).isPresent();
    }

    public String forStorage(String rawEmail) {
        return EmailIdentity.canonicalize(rawEmail);
    }
}
