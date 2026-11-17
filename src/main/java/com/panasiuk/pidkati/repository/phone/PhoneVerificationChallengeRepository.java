package com.panasiuk.pidkati.repository.phone;

import com.panasiuk.pidkati.model.phone.PhoneVerificationChallenge;
import com.panasiuk.pidkati.model.phone.PhoneVerificationPurpose;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PhoneVerificationChallengeRepository extends MongoRepository<PhoneVerificationChallenge, String> {

    Optional<PhoneVerificationChallenge> findByVerificationTokenAndConsumedFalse(String verificationToken);

    Optional<PhoneVerificationChallenge> findFirstByPhoneAndPurposeOrderByCodeSentAtDesc(
        String phone,
        PhoneVerificationPurpose purpose
    );

    List<PhoneVerificationChallenge> findByPhoneAndPurposeAndConsumedFalse(
        String phone,
        PhoneVerificationPurpose purpose
    );

    long countByPhoneAndCodeSentAtAfter(String phone, Instant since);

    void deleteByUserLogin(String userLogin);
}
