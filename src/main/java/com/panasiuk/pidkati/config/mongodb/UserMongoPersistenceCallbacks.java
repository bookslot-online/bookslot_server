package com.panasiuk.pidkati.config.mongodb;

import com.panasiuk.pidkati.model.users.User;
import org.bson.Document;
import org.springframework.data.mongodb.core.mapping.event.AfterConvertCallback;
import org.springframework.data.mongodb.core.mapping.event.AfterSaveCallback;
import org.springframework.stereotype.Component;

/**
 * Marks {@link User} as loaded/persisted so {@link org.springframework.data.domain.Persistable#isNew()} does not
 * treat legacy documents (no {@code version} field yet) as inserts.
 * <p>
 * JPA {@code @PostLoad} is not invoked for MongoDB {@code @Document} types; Spring Data MongoDB uses entity callbacks
 * instead.
 */
@Component
public class UserMongoPersistenceCallbacks implements AfterConvertCallback<User>, AfterSaveCallback<User> {

    private static final String USERS_COLLECTION = "users";

    @Override
    public User onAfterConvert(User entity, Document document, String collection) {
        if (entity != null && USERS_COLLECTION.equals(collection)) {
            entity.setLoadedFromDatabase(true);
        }
        return entity;
    }

    @Override
    public User onAfterSave(User entity, Document document, String collection) {
        if (entity != null && USERS_COLLECTION.equals(collection)) {
            entity.setLoadedFromDatabase(true);
        }
        return entity;
    }
}
