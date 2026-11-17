package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.VenueCustomerAccountStatus;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import org.apache.commons.lang3.StringUtils;

import java.util.Map;

public final class VenueCustomerAccountStatusResolver {

    private static final String PARAM_OAUTH_PROVIDER = "oauthProvider";

    private VenueCustomerAccountStatusResolver() {
    }

    public static VenueCustomerAccountStatus resolve(User user) {
        if (user == null) {
            return VenueCustomerAccountStatus.NONE;
        }
        if (isPhoneOnlyAccount(user)) {
            return VenueCustomerAccountStatus.PHONE_ONLY;
        }
        return VenueCustomerAccountStatus.COMPLETE;
    }

    public static boolean isPhoneOnlyAccount(User user) {
        if (user == null) {
            return false;
        }
        if (hasOAuthProvider(user.getParameters())) {
            return false;
        }
        if (UserPasswordCredentials.isEnabled(user) && StringUtils.isNotBlank(user.getEmail())) {
            return false;
        }
        return StringUtils.isBlank(user.getEmail()) || !UserPasswordCredentials.isEnabled(user);
    }

    private static boolean hasOAuthProvider(Map<String, Object> params) {
        if (params == null) {
            return false;
        }
        Object provider = params.get(PARAM_OAUTH_PROVIDER);
        return provider != null && StringUtils.isNotBlank(String.valueOf(provider));
    }
}
