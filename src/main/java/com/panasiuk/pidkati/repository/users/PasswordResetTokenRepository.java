package com.panasiuk.pidkati.repository.users;

import com.panasiuk.pidkati.model.users.PasswordResetToken;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PasswordResetTokenRepository extends MongoRepository<PasswordResetToken, String> {

    long countByEmailAndCreatedAtAfter(String email, Instant since);

    List<PasswordResetToken> findByUserLoginAndConsumedFalse(String userLogin);

    Optional<PasswordResetToken> findByTokenHashAndConsumedFalse(String tokenHash);
}
