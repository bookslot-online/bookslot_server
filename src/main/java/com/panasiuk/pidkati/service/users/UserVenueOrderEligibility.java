package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.Map;

/** Per-user override for venue phone-order eligibility (admin unblock). */
public final class UserVenueOrderEligibility {

    public static final String PARAM_VENUE_ORDER_ELIGIBILITY_OVERRIDE = "venueOrderEligibilityOverride";

    private UserVenueOrderEligibility() {
    }

    public static boolean hasOverride(User user) {
        if (user == null || user.getParameters() == null) {
            return false;
        }
        Object flag = user.getParameters().get(PARAM_VENUE_ORDER_ELIGIBILITY_OVERRIDE);
        if (flag instanceof Boolean enabled) {
            return enabled;
        }
        return flag != null && Boolean.parseBoolean(String.valueOf(flag));
    }

    public static void enableOverride(User user) {
        Map<String, Object> params = user.getParameters() != null
                ? new HashMap<>(user.getParameters())
                : new HashMap<>();
        params.put(PARAM_VENUE_ORDER_ELIGIBILITY_OVERRIDE, true);
        user.setParameters(params);
    }

    public static void clearOverride(User user) {
        if (user == null || user.getParameters() == null) {
            return;
        }
        Map<String, Object> params = new HashMap<>(user.getParameters());
        params.remove(PARAM_VENUE_ORDER_ELIGIBILITY_OVERRIDE);
        user.setParameters(params.isEmpty() ? null : params);
    }

    public static String readOverrideLogin(User user) {
        return user == null ? null : StringUtils.trimToNull(user.getLogin());
    }
}
