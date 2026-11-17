package com.panasiuk.pidkati.dto.users;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import com.panasiuk.pidkati.service.users.UserProfileCompletion;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

/**
 * DTO for sanitized user information (without sensitive data).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class SanitizedUserDTO {

    private String login;
    private String email;
    private String phone;
    private String firstName;
    private String lastName;
    private boolean active;
    private List<String> roles;
    private String locale;
    private Map<String, Object> parameters;
    private boolean passwordCredentialsEnabled;
    private boolean profileSetupComplete;

    public static SanitizedUserDTO from(User u) {
        SanitizedUserDTO s = new SanitizedUserDTO();
        s.setLogin(u.getLogin());
        s.setEmail(u.getEmail());
        s.setPhone(u.getPhone());
        s.setFirstName(u.getFirstName());
        s.setLastName(u.getLastName());
        s.setActive(u.isActive());
        s.setRoles(u.getRoles());
        s.setLocale(u.getLocale());
        s.setParameters(u.getParameters());
        s.setPasswordCredentialsEnabled(UserPasswordCredentials.isEnabled(u));
        s.setProfileSetupComplete(UserProfileCompletion.isComplete(u));
        return s;
    }
}
