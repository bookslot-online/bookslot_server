package com.panasiuk.pidkati.repository.email;

import com.panasiuk.pidkati.model.email.EmailVerificationChallenge;
import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EmailVerificationChallengeRepository extends MongoRepository<EmailVerificationChallenge, String> {

    Optional<EmailVerificationChallenge> findByVerificationTokenAndConsumedFalse(String verificationToken);

    Optional<EmailVerificationChallenge> findFirstByEmailAndPurposeOrderByCodeSentAtDesc(
        String email,
        EmailVerificationPurpose purpose
    );

    List<EmailVerificationChallenge> findByEmailAndPurposeAndConsumedFalse(
        String email,
        EmailVerificationPurpose purpose
    );

    long countByEmailAndCodeSentAtAfter(String email, Instant since);

    /** Oldest verification challenge sent within the window — used to compute when the hourly send cap resets. */
    Optional<EmailVerificationChallenge> findFirstByEmailAndCodeSentAtAfterOrderByCodeSentAtAsc(
        String email,
        Instant since
    );

    void deleteByUserLogin(String userLogin);
}
