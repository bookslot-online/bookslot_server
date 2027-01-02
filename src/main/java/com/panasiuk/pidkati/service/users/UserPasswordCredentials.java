package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * Tracks whether the user has set a login password (as opposed to OAuth-only placeholder).
 */
public final class UserPasswordCredentials {

    public static final String PARAM_PASSWORD_CREDENTIALS_ENABLED = "passwordCredentialsEnabled";
    private static final String PARAM_OAUTH_PROVIDER = "oauthProvider";

    private UserPasswordCredentials() {
    }

    public static boolean isEnabled(User user) {
        if (user == null) {
            return false;
        }
        Map<String, Object> params = user.getParameters();
        if (params == null) {
            return !hasOAuthProvider(null);
        }
        Object flag = params.get(PARAM_PASSWORD_CREDENTIALS_ENABLED);
        if (flag instanceof Boolean enabled) {
            return enabled;
        }
        if (flag != null) {
            return Boolean.parseBoolean(String.valueOf(flag));
        }
        return !hasOAuthProvider(params);
    }

    public static void enable(User user) {
        Map<String, Object> params = user.getParameters() != null
            ? new HashMap<>(user.getParameters())
            : new HashMap<>();
        params.put(PARAM_PASSWORD_CREDENTIALS_ENABLED, true);
        user.setParameters(params);
    }

    public static void disableForOAuthSignup(User user) {
        Map<String, Object> params = user.getParameters() != null
            ? new HashMap<>(user.getParameters())
            : new HashMap<>();
        params.put(PARAM_PASSWORD_CREDENTIALS_ENABLED, false);
        user.setParameters(params);
    }

    private static boolean hasOAuthProvider(Map<String, Object> params) {
        if (params == null) {
            return false;
        }
        Object provider = params.get(PARAM_OAUTH_PROVIDER);
        return provider != null && StringUtils.isNotBlank(String.valueOf(provider));
    }
}
