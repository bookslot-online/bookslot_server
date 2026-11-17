package com.panasiuk.pidkati.repository.security;

import com.panasiuk.pidkati.model.security.MfaChallenge;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.Optional;

public interface MfaChallengeRepository extends MongoRepository<MfaChallenge, String> {

    Optional<MfaChallenge> findByIdAndExpiresAtAfter(String id, Instant now);

    void deleteByLogin(String login);
}
