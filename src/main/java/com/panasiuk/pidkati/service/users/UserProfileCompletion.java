package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;
import org.apache.commons.lang3.StringUtils;

public final class UserProfileCompletion {

    private UserProfileCompletion() {
    }

    public static boolean isComplete(User user) {
        if (user == null) {
            return false;
        }
        return StringUtils.isNotBlank(user.getPhone());
    }
}
