package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.model.users.User;

import java.util.Collection;

public final class SalonAdminRoles {

    private SalonAdminRoles() {}

    public static boolean requiresPrivilegedStepUp(User user) {
        if (user == null) {
            return false;
        }
        return hasSalonAdminRole(user.getRoles());
    }

    public static boolean hasSalonAdminRole(Collection<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return false;
        }
        for (String role : roles) {
            if ("SALON_OWNER".equals(role) || "SALON_ADMIN".equals(role)) {
                return true;
            }
        }
        return false;
    }
}
