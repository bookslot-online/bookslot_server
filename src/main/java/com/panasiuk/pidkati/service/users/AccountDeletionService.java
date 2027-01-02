package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;

public interface AccountDeletionService {

    void requestDeletion(String login, String frontendOrigin);

    void cancelByToken(String token);

    boolean restoreIfPendingDeletion(User user);

    boolean isPendingDeletion(User user);
}
