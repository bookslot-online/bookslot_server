package com.panasiuk.pidkati.service.users;

public interface PasswordResetService {

    void requestReset(String rawEmail);

    void confirmReset(String token, String newPassword);
}
