package com.panasiuk.pidkati.service.email;

import com.panasiuk.pidkati.model.users.User;

public interface PasswordResetEmailService {

    void sendPasswordResetLink(User user, String resetToken);
}
