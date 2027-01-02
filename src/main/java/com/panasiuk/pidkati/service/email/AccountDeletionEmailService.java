package com.panasiuk.pidkati.service.email;

import com.panasiuk.pidkati.model.users.User;

public interface AccountDeletionEmailService {

    void sendDeletionRequested(User user, String cancelToken, String frontendOrigin);
}
