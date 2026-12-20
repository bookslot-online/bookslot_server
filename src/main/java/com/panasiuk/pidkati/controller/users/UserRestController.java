package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.SanitizedUserDTO;
import com.panasiuk.pidkati.dto.users.SetPasswordRequestDTO;
import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import com.panasiuk.pidkati.model.phone.PhoneVerificationPurpose;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.EmailVerificationService;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.phone.PhoneVerificationService;
import com.panasiuk.pidkati.service.users.AccountDeletionService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import com.panasiuk.pidkati.service.users.UserParameterTenantKeys;
import com.panasiuk.pidkati.service.security.SensitiveChangeStepUpService;
import com.panasiuk.pidkati.service.users.UserPasswordSetupService;
import com.panasiuk.pidkati.service.users.UserProfileCompletion;
import com.panasiuk.pidkati.security.auth.ServletResponses;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class UserRestController {

    private final UserRepository userRepository;
    private final PhoneVerificationService phoneVerificationService;
    private final EmailVerificationService emailVerificationService;
    private final PhoneNumberNormalizer phoneNumberNormalizer;
    private final AccountDeletionService accountDeletionService;
    private final UserPasswordSetupService userPasswordSetupService;
    private final AuthSessionService authSessionService;
    private final AvailabilityCheckCache availabilityCheckCache;
    private final SensitiveChangeStepUpService sensitiveChangeStepUpService;

    @GetMapping("/me")
    public ResponseEntity<SanitizedUserDTO> me(Authentication auth) {
        if (auth == null || auth.getName() == null) return ResponseEntity.status(401).build();
        Optional<User> userOpt = userRepository.findById(auth.getName());
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(404).build();
        }
        return ResponseEntity.ok(SanitizedUserDTO.from(userOpt.get()));
    }

    @PutMapping("/me/password")
    public ResponseEntity<AuthResponseDTO> setPassword(@RequestBody SetPasswordRequestDTO req,
                                                       Authentication auth,
                                                       HttpServletRequest request) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(401).build();
        }
        AuthResponseDTO response = userPasswordSetupService.setupInitialPassword(
            auth.getName(),
            req != null ? req.getPassword() : null,
            req != null ? req.getCurrentPassword() : null,
            req != null ? req.getMfaCode() : null,
            request
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/me/refresh-session")
    public ResponseEntity<AuthResponseDTO> refreshSession(Authentication auth, HttpServletRequest request) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(401).build();
        }
        Optional<User> userOpt = userRepository.findById(auth.getName());
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(404).build();
        }
        User user = userOpt.get();
        if (!UserProfileCompletion.isComplete(user)) {
            return ResponseEntity.status(403).build();
        }
        AuthSessionContext context = authSessionService.resolveContext(request);
        AuthResponseDTO response = authSessionService.createSession(user, context, request, ServletResponses.current());
        return ResponseEntity.ok(response);
    }

    @PutMapping("/me")
    public ResponseEntity<SanitizedUserDTO> updateMe(@RequestBody UpdateUserRequest req,
                                                     Authentication auth) {
        if (auth == null || auth.getName() == null) return ResponseEntity.status(401).build();
        String login = auth.getName();

        Optional<User> opt = userRepository.findById(login);
        if (opt.isEmpty()) return ResponseEntity.status(404).build();

        User u = opt.get();
        User before = identifierSnapshot(u);

        if (req.getFirstName() != null) u.setFirstName(req.getFirstName());
        if (req.getLastName() != null) u.setLastName(req.getLastName());
        if (req.getEmail() != null) {
            applyEmailUpdate(
                u,
                login,
                req.getEmail(),
                req.getEmailVerificationToken(),
                req.getCurrentPassword(),
                req.getMfaCode()
            );
        }
        if (req.getPhone() != null) {
            applyPhoneUpdate(u, login, req.getPhone(), req.getPhoneVerificationToken(), req.getEmailVerificationToken());
        }
        if (req.getLocale() != null) {
            applyLocaleUpdate(u, req.getLocale());
        }
        if (req.getZoneId() != null) u.setZoneId(req.getZoneId());
        if (req.getAge() != null) u.setAge(req.getAge());
        if (req.getNote() != null) u.setNote(req.getNote());
        if (req.getParameters() != null) {
            Map<String, Object> existing = u.getParameters();
            Map<String, Object> merged = new LinkedHashMap<>();
            if (existing != null) {
                merged.putAll(existing);
            }
            merged.putAll(UserParameterTenantKeys.stripClientOverrides(req.getParameters()));
            if (existing != null) {
                existing.forEach((k, v) -> {
                    if (k != null) {
                        String normalized = k.toLowerCase(java.util.Locale.ROOT);
                        if ("workspaceid".equals(normalized)
                                || "bookslotworkspaceid".equals(normalized)
                                || "owneruserid".equals(normalized)) {
                            merged.put(k, v);
                        }
                    }
                });
            }
            u.setParameters(merged);
        }
        if (req.getExpirationDate() != null) u.setExpirationDate(req.getExpirationDate());

        userRepository.save(u);
        availabilityCheckCache.syncUserIdentifiers(before, u);
        return ResponseEntity.ok(SanitizedUserDTO.from(u));
    }

    private static User identifierSnapshot(User user) {
        return new User()
            .setLogin(user.getLogin())
            .setEmail(user.getEmail())
            .setPhone(user.getPhone());
    }

    private void applyLocaleUpdate(User user, String rawLocale) {
        if (StringUtils.isBlank(rawLocale)) {
            throw new IllegalArgumentException("Locale is required");
        }
        String normalizedLocale = rawLocale.trim();
        if (Objects.equals(user.getLocale(), normalizedLocale)) {
            return;
        }
        user.setLocale(normalizedLocale);
    }

    private void applyEmailUpdate(
            User user,
            String login,
            String rawEmail,
            String verificationToken,
            String currentPassword,
            String mfaCode) {
        if (StringUtils.isBlank(rawEmail)) {
            throw new IllegalArgumentException("Email is required");
        }
        String normalizedEmail = rawEmail.trim().toLowerCase(java.util.Locale.ROOT);
        if (Objects.equals(
            user.getEmail() != null ? user.getEmail().trim().toLowerCase(java.util.Locale.ROOT) : "",
            normalizedEmail)) {
            return;
        }
        if (StringUtils.isBlank(verificationToken)) {
            throw new IllegalArgumentException("Email verification is required");
        }
        sensitiveChangeStepUpService.requireIfSalonAdmin(user, currentPassword, mfaCode);
        emailVerificationService.consumeToken(
            verificationToken,
            normalizedEmail,
            EmailVerificationPurpose.CHANGE_EMAIL,
            login
        );
        user.setEmail(normalizedEmail);
    }

    private void applyPhoneUpdate(
            User user,
            String login,
            String rawPhone,
            String phoneVerificationToken,
            String emailVerificationToken) {
        if (StringUtils.isBlank(rawPhone)) {
            throw new IllegalArgumentException("Phone number is required");
        }
        String normalizedPhone = phoneNumberNormalizer.normalize(rawPhone);
        if (Objects.equals(user.getPhone(), normalizedPhone)) {
            return;
        }
        boolean firstPhone = StringUtils.isBlank(user.getPhone());
        PhoneVerificationPurpose purpose = firstPhone
            ? PhoneVerificationPurpose.OAUTH_ONBOARDING
            : PhoneVerificationPurpose.CHANGE_PHONE;
        if (firstPhone && StringUtils.isNotBlank(emailVerificationToken)) {
            if (StringUtils.isBlank(user.getEmail())) {
                throw new IllegalArgumentException("Email is required");
            }
            emailVerificationService.consumeToken(
                emailVerificationToken,
                user.getEmail(),
                EmailVerificationPurpose.OAUTH_ONBOARDING,
                login
            );
        } else if (firstPhone && StringUtils.isBlank(user.getEmail())) {
            throw new IllegalArgumentException("Email verification is required");
        }
        phoneVerificationService.consumeToken(phoneVerificationToken, normalizedPhone, purpose, login);
        user.setPhone(normalizedPhone);
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMe(
            Authentication auth,
            @RequestParam(name = "frontendOrigin", required = false) String frontendOrigin) {
        if (auth == null || auth.getName() == null) return ResponseEntity.status(401).build();
        String login = auth.getName();
        if (userRepository.findById(login).isEmpty()) return ResponseEntity.status(404).build();
        accountDeletionService.requestDeletion(login, frontendOrigin);
        return ResponseEntity.noContent().build();
    }

    public static class UpdateUserRequest {
        private String firstName;
        private String lastName;
        private String email;
        private String phone;
        private String phoneVerificationToken;
        private String emailVerificationToken;
        private String currentPassword;
        private String mfaCode;
        private String locale;
        private String zoneId;
        private BigDecimal age;
        private String note;
        private Map<String, Object> parameters;
        private LocalDateTime expirationDate;

        public String getFirstName() { return firstName; }
        public void setFirstName(String firstName) { this.firstName = firstName; }
        public String getLastName() { return lastName; }
        public void setLastName(String lastName) { this.lastName = lastName; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }
        public String getPhoneVerificationToken() { return phoneVerificationToken; }
        public void setPhoneVerificationToken(String phoneVerificationToken) { this.phoneVerificationToken = phoneVerificationToken; }
        public String getEmailVerificationToken() { return emailVerificationToken; }
        public void setEmailVerificationToken(String emailVerificationToken) { this.emailVerificationToken = emailVerificationToken; }
        public String getCurrentPassword() { return currentPassword; }
        public void setCurrentPassword(String currentPassword) { this.currentPassword = currentPassword; }
        public String getMfaCode() { return mfaCode; }
        public void setMfaCode(String mfaCode) { this.mfaCode = mfaCode; }
        public String getLocale() { return locale; }
        public void setLocale(String locale) { this.locale = locale; }
        public String getZoneId() { return zoneId; }
        public void setZoneId(String zoneId) { this.zoneId = zoneId; }
        public BigDecimal getAge() { return age; }
        public void setAge(BigDecimal age) { this.age = age; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
        public Map<String, Object> getParameters() { return parameters; }
        public void setParameters(Map<String, Object> parameters) { this.parameters = parameters; }
        public LocalDateTime getExpirationDate() { return expirationDate; }
        public void setExpirationDate(LocalDateTime expirationDate) { this.expirationDate = expirationDate; }
    }
}
