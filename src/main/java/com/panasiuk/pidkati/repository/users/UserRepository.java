package com.panasiuk.pidkati.repository.users;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.users.UserAccountStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    Optional<User> findByCanonicalEmail(String canonicalEmail);
    boolean existsByCanonicalEmail(String canonicalEmail);

    Optional<User> findByAccountDeletionCancelToken(String token);

    List<User> findByAccountStatusAndAccountDeletionScheduledAtBefore(
        UserAccountStatus accountStatus,
        LocalDateTime scheduledBefore
    );

    Optional<User> findByPhone(String phone);
    boolean existsByPhone(String phone);

    @Query("{ 'parameters.oauthProvider': ?0, 'parameters.oauthSubject': ?1 }")
    Optional<User> findByOauthProviderAndOauthSubject(String oauthProvider, String oauthSubject);

    @Query("{ 'active': true, 'roles': 'COURIER', 'parameters.shopCityId': { $in: ?0 } }")
    List<User> findActiveCouriersForShopCities(Collection<String> shopCityIds);

    @Query("{ 'login': ?0, 'active': true, 'roles': 'COURIER', 'parameters.shopCityId': { $in: ?1 } }")
    Optional<User> findActiveCourierForLoginAndShopCities(String login, Collection<String> shopCityIds);

    /** Active users holding any of the given roles (used by the analytics staff picker). */
    @Query("{ 'active': true, 'roles': { $in: ?0 } }")
    List<User> findActiveByRoles(Collection<String> roles);

    /** Active users holding any of the given roles and assigned to one of the given shop cities (venue shift staff picker). */
    @Query("{ 'active': true, 'roles': { $in: ?0 }, 'parameters.shopCityId': { $in: ?1 } }")
    List<User> findActiveStaffByRolesForShopCities(Collection<String> roles, Collection<String> cityIds);

}