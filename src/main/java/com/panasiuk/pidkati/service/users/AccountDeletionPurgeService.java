package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;

public interface AccountDeletionPurgeService {

    void purgePermanently(User user);
}
