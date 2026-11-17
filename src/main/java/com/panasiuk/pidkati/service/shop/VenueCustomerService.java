package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.VenueCustomerLookupDTO;
import com.panasiuk.pidkati.dto.users.UserDeliveryAddressBookDTO;
import com.panasiuk.pidkati.model.shop.VenueCustomerAccountStatus;
import com.panasiuk.pidkati.model.shop.VenueCustomerOrderBlockReason;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import com.panasiuk.pidkati.service.users.UserDeliveryAddressBookService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/**
 * Lets venue/admin staff look up a customer account by phone (to pre-fill the
 * phone-order form) and, with the customer's consent, create a lightweight
 * phone-only account so a phone order can be linked to a real account.
 *
 * <p>Lookup always returns a result (never 404): when no account exists the
 * status is {@link VenueCustomerAccountStatus#NONE} and the eligibility check
 * still runs so the operator can see whether the phone is blocked.
 */
@Service
@RequiredArgsConstructor
public class VenueCustomerService {

    private static final int LOGIN_MAX_LENGTH = 32;

    private final UserRepository userRepository;
    private final PhoneNumberNormalizer phoneNumberNormalizer;
    private final UserDeliveryAddressBookService userDeliveryAddressBookService;
    private final VenueCustomerOrderEligibilityService eligibilityService;
    private final AvailabilityCheckCache availabilityCheckCache;

    public VenueCustomerLookupDTO lookupByPhone(String rawPhone) {
        String normalizedPhone = phoneNumberNormalizer.normalize(rawPhone);
        User user = userRepository.findByPhone(normalizedPhone).orElse(null);
        String customerLogin = user != null ? user.getLogin() : null;

        VenueCustomerOrderEligibility eligibility = eligibilityService.check(normalizedPhone, customerLogin);

        VenueCustomerLookupDTO dto = user != null ? toLookupDto(user) : new VenueCustomerLookupDTO();
        dto.setPhone(normalizedPhone);
        dto.setAccountStatus(VenueCustomerAccountStatusResolver.resolve(user));
        dto.setOrderEligible(eligibility.isEligible());
        dto.setBlockReason(eligibility.getBlockReason());
        dto.setBanDaysLeft(eligibility.getBanDaysLeft());
        return dto;
    }

    /**
     * Creates a phone-only account (no email, no password) for a customer who
     * consented during a staff phone order. The customer can later complete the
     * account (set email/password) and claim it.
     *
     * @param locale spoken language chosen by the cashier for this customer (uk, en,
     *               cs, …). Falls back to {@code uk} when blank so the SMS invite and
     *               the account's interface language match the customer, not the cashier.
     */
    public User createPhoneOnlyAccount(String normalizedPhone, String firstName, String lastName, String locale) {
        User user = new User();
        user.setLogin(generateUniqueLoginForPhone(normalizedPhone));
        user.setEmail(null);
        user.setFirstName(blankToDefault(firstName, "—"));
        user.setLastName(blankToDefault(lastName, "—"));
        user.setPhone(normalizedPhone);
        user.setLocale(resolveAccountLocale(locale));
        user.setZoneId("Europe/Kyiv");
        user.setAge(java.math.BigDecimal.ZERO);
        user.setActive(true);
        user.setRoles(java.util.List.of("USER"));
        user.setExpirationDate((java.time.LocalDateTime) null);
        User saved = userRepository.save(user);
        availabilityCheckCache.markUserTaken(saved);
        return saved;
    }

    private static String resolveAccountLocale(String rawLocale) {
        if (rawLocale == null) {
            return "uk";
        }
        String trimmed = rawLocale.trim();
        return trimmed.isEmpty() ? "uk" : trimmed;
    }

    private VenueCustomerLookupDTO toLookupDto(User user) {
        UserDeliveryAddressBookDTO addressBook = userDeliveryAddressBookService.getOrEmpty(user.getLogin());
        return new VenueCustomerLookupDTO()
                .setLogin(user.getLogin())
                .setPhone(user.getPhone())
                .setFirstName(user.getFirstName())
                .setLastName(user.getLastName())
                .setLocale(user.getLocale())
                .setAddressBook(addressBook);
    }

    private String generateUniqueLoginForPhone(String normalizedPhone) {
        String digits = normalizedPhone == null ? "" : normalizedPhone.replaceAll("[^0-9]", "");
        String base = "phone" + digits;
        if (base.length() > LOGIN_MAX_LENGTH) {
            base = base.substring(0, LOGIN_MAX_LENGTH);
        }
        String candidate = base;
        int suffix = 1;
        while (userRepository.findById(candidate).isPresent()) {
            String suffixValue = "-" + suffix++;
            int maxBase = LOGIN_MAX_LENGTH - suffixValue.length();
            String trimmed = base.length() > maxBase ? base.substring(0, maxBase) : base;
            candidate = trimmed + suffixValue;
        }
        if (candidate.isBlank()) {
            candidate = "phone-" + UUID.randomUUID().toString().substring(0, 8);
        }
        return candidate;
    }

    private static String blankToDefault(String value, String fallback) {
        if (value == null) return fallback;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }
}
