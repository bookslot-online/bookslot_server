package com.panasiuk.pidkati.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;

public final class SecurityRoleUtils {

    private SecurityRoleUtils() {
    }

    public static List<String> resolveRoles(Authentication authentication) {
        if (authentication == null) {
            return List.of();
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(SecurityRoleUtils::stripRolePrefix)
                .toList();
    }

    public static boolean isAdminLike(List<String> roles) {
        return roles.contains("ADMIN") || roles.contains("SUPERADMIN");
    }

    private static String stripRolePrefix(String authority) {
        if (authority != null && authority.startsWith("ROLE_")) {
            return authority.substring(5);
        }
        return authority;
    }
}
