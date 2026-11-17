package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ShopStaffCityService {

    public static final String PARAM_SHOP_CITY_ID = "shopCityId";
    public static final String PARAM_SHOP_BRANCH_ID = "shopBranchId";

    /**
     * Prague branch ids. Before the city/branch model split these were stored in
     * {@link #PARAM_SHOP_CITY_ID}; legacy staff records still carry a branch id there, so we fall
     * back to it when resolving the staff branch.
     */
    private static final java.util.Set<String> PRAHA_BRANCH_IDS =
            java.util.Set.of("cz_praha_holesovice", "cz_praha_vrsovice");

    private final UserRepository userRepository;

    public String requireStaffCityId(String login) {
        String city = getStaffCityIdOrNull(login);
        if (city == null) {
            throw new IllegalStateException("Staff user must have parameters." + PARAM_SHOP_CITY_ID + " set");
        }
        return city;
    }

    /**
     * Returns the staff user's shop city id (normalized), or {@code null} when the user has no
     * city assignment. Used for admin endpoints where a global SUPERADMIN/ADMIN without a fixed
     * venue should be allowed to act across all cities.
     */
    public String getStaffCityIdOrNull(String login) {
        if (login == null || login.isBlank()) {
            return null;
        }
        return userRepository.findById(login)
                .map(u -> u.getParameters() == null ? null : u.getParameters().get(PARAM_SHOP_CITY_ID))
                .filter(raw -> raw != null && !String.valueOf(raw).trim().isEmpty())
                .map(raw -> ShopCityAliases.normalize(String.valueOf(raw).trim()))
                .orElse(null);
    }

    /**
     * Returns the staff user's branch id (verbatim, frontend-defined), or {@code null} when the
     * user has no branch assignment. Used to scope promo codes to a specific branch.
     * <p>Legacy Prague staff stored their branch in {@link #PARAM_SHOP_CITY_ID} (e.g.
     * {@code cz_praha_vrsovice}); when {@link #PARAM_SHOP_BRANCH_ID} is absent we fall back to that
     * value so those staff keep being scoped to their branch after the city/branch model split.
     */
    public String getStaffBranchIdOrNull(String login) {
        if (login == null || login.isBlank()) {
            return null;
        }
        return userRepository.findById(login)
                .map(u -> {
                    if (u.getParameters() == null) {
                        return null;
                    }
                    Object branch = u.getParameters().get(PARAM_SHOP_BRANCH_ID);
                    if (branch != null && !String.valueOf(branch).trim().isEmpty()) {
                        return String.valueOf(branch).trim();
                    }
                    // Fall back to a legacy Prague branch id stored in shopCityId.
                    Object city = u.getParameters().get(PARAM_SHOP_CITY_ID);
                    if (city != null) {
                        String raw = String.valueOf(city).trim();
                        if (PRAHA_BRANCH_IDS.contains(raw)) {
                            return raw;
                        }
                    }
                    return null;
                })
                .orElse(null);
    }
}
