package com.panasiuk.pidkati.repository.users;

import com.panasiuk.pidkati.model.users.LoginThrottleState;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface LoginThrottleStateRepository extends MongoRepository<LoginThrottleState, String> {
}
