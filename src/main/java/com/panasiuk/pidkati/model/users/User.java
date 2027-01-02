package com.panasiuk.pidkati.model.users;

import com.panasiuk.pidkati.common.annotations.HiddenFeature;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.common.annotations.LongStringFeature;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.annotation.Version;
import org.springframework.data.domain.Persistable;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "users")
public class User implements Persistable<String> {

	@Id
	@NotBlank
	private String login;

	@EqualsAndHashCode.Exclude
	@Version
	private Long version;

	/**
	 * Documents created before {@link #version} existed load with {@code version == null}. Without this flag,
	 * Spring Data would treat them as new and {@code save()} would INSERT → duplicate key on {@code _id}.
	 */
	@EqualsAndHashCode.Exclude
	@ToString.Exclude
	@Transient
	private boolean loadedFromDatabase;

	@Override
	public String getId() {
		return login;
	}

	@Override
	public boolean isNew() {
		return getVersion() == null && !loadedFromDatabase;
	}

	@Email
	@NotBlank
	private String email;

	private String canonicalEmail;

	@NotBlank
	private String firstName;

	@NotBlank
	private String lastName;

    @HiddenFeature
	private String password;

	private String phone;

	private String locale;

	private String zoneId;

    private BigDecimal age;

    @LongStringFeature
    private String note;

	private boolean active;

	private UserAccountStatus accountStatus;

	private LocalDateTime accountDeletionRequestedAt;

	private LocalDateTime accountDeletionScheduledAt;

	private String accountDeletionCancelToken;

	@NotBlank
	private List<String> roles;

	@Transient
	private Map<String, String> details = new HashMap<>();

	private Map<String, Object> parameters;

	private LocalDateTime expirationDate;

    private UserMfaSettings mfa;

	private Instant termsAcceptedAt;

}