/*
 * Copyright (C) 2023 MEDIA SOLUTIONS
 * All Rights Reserved.  No use, copying or distribution of this
 * work may be made except in accordance with a valid license
 * agreement from MEDIA SOLUTIONS. This notice must be
 * included on all copies, modifications and derivatives of this
 * work.
 *
 * MEDIA SOLUTIONS MAKES NO REPRESENTATIONS OR WARRANTIES
 * ABOUT THE SUITABILITY OF THE SOFTWARE, EITHER EXPRESSED OR IMPLIED,
 * INCLUDING BUT NOT LIMITED TO THE IMPLIED WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE, OR NON-INFRINGEMENT.
 * MEDIA SOLUTIONS SHALL NOT BE LIABLE FOR ANY DAMAGES
 * SUFFERED BY LICENSEE AS A RESULT OF USING, MODIFYING OR DISTRIBUTING
 * THIS SOFTWARE OR ITS DERIVATIVES.
 */
package com.panasiuk.pidkati.dto.users;

import com.panasiuk.pidkati.common.annotations.LongStringFeature;
import com.panasiuk.pidkati.model.users.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.apache.commons.lang3.StringUtils.isEmpty;

/**
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Getter @Setter @ToString @EqualsAndHashCode
@Accessors(chain = true)
public class UserDTO implements Serializable {

	@NotBlank
	private String login;

	@Email
	@NotBlank
	private String email;

    @NotBlank
	private String firstName;

    @NotBlank
	private String lastName;

	private String password;

	private String phone;

	private String locale;

	private String zoneId;

    private BigDecimal age;

    @LongStringFeature
    private String note;

	private boolean active;

    @NotBlank
	private List<String> roles;

	private Map<String, Object> parameters;

    public User register(PasswordEncoder encoder) {
        return new User()
                .setLogin(getLogin())
                .setEmail(getEmail())
                .setFirstName(getFirstName())
                .setLastName(getLastName())
                .setPhone(getPhone())
                .setLocale(getLocale())
                .setZoneId(getZoneId())
                .setAge(getAge())
                .setActive(isActive())
                .setRoles(getRoles())
                .setPassword(isEmpty(getPassword()) ? null : encoder.encode(getPassword()))
				.setParameters(getParameters())
                .setNote(getNote());
    }

    public User merge(User user) {
        user.setEmail(getEmail());
        user.setFirstName(getFirstName());
        user.setLastName(getLastName());
        user.setPhone(getPhone());
        user.setLocale(getLocale());
        user.setZoneId(getZoneId());
        user.setAge(getAge());
        user.setActive(isActive());
        user.setRoles(getRoles());
        // Note: Subscription is now managed through UserSubscriptionRepository, not User model
        if (getParameters() != null) {
            Map<String, Object> merged = new LinkedHashMap<>();
            if (user.getParameters() != null) {
                merged.putAll(user.getParameters());
            }
            merged.putAll(getParameters());
            user.setParameters(merged);
        }
        user.setNote(getNote());

        return user;
    }

    public static UserDTO fromEntity(User user) {
        return new UserDTO()
                .setLogin(user.getLogin())
                .setEmail(user.getEmail())
                .setFirstName(user.getFirstName())
                .setLastName(user.getLastName())
                .setPhone(user.getPhone())
                .setLocale(user.getLocale())
                .setZoneId(user.getZoneId())
                .setAge(user.getAge())
                .setActive(user.isActive())
                .setRoles(user.getRoles())
                // Note: Subscription is now managed through UserSubscriptionRepository, not User model
                .setParameters(user.getParameters());
    }

}
