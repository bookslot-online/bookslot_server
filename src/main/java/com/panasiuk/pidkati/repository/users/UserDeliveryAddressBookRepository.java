package com.panasiuk.pidkati.repository.users;

import com.panasiuk.pidkati.model.users.UserDeliveryAddressBook;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UserDeliveryAddressBookRepository extends MongoRepository<UserDeliveryAddressBook, String> {}
