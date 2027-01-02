package com.panasiuk.pidkati.repository.users;

import com.panasiuk.pidkati.model.users.PhoneOrderAccountInviteToken;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface PhoneOrderAccountInviteTokenRepository extends MongoRepository<PhoneOrderAccountInviteToken, String> {

    Optional<PhoneOrderAccountInviteToken> findByTokenHashAndConsumedFalse(String tokenHash);

    List<PhoneOrderAccountInviteToken> findByUserLoginAndConsumedFalse(String userLogin);
}
