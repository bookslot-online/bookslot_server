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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VenueCustomerServiceTest {

    private static final String RAW_PHONE = "+380501234567";
    private static final String PHONE = "+380501234567";
    private static final String LOGIN = "phone380501234567";

    @Mock private UserRepository userRepository;
    @Mock private UserDeliveryAddressBookService userDeliveryAddressBookService;
    @Mock private VenueCustomerOrderEligibilityService eligibilityService;
    @Mock private AvailabilityCheckCache availabilityCheckCache;

    private VenueCustomerService service;

    @BeforeEach
    void setUp() {
        service = new VenueCustomerService(
                userRepository,
                new PhoneNumberNormalizer(),
                userDeliveryAddressBookService,
                eligibilityService,
                availabilityCheckCache);
    }

    @Test
    void lookup_noAccount_returnsNoneWithEligibility() {
        when(userRepository.findByPhone(eq(PHONE))).thenReturn(Optional.empty());
        when(eligibilityService.check(eq(PHONE), eq(null)))
                .thenReturn(VenueCustomerOrderEligibility.eligible());

        VenueCustomerLookupDTO dto = service.lookupByPhone(RAW_PHONE);

        assertThat(dto.getAccountStatus()).isEqualTo(VenueCustomerAccountStatus.NONE);
        assertThat(dto.isOrderEligible()).isTrue();
        assertThat(dto.getBlockReason()).isNull();
        assertThat(dto.getPhone()).isEqualTo(PHONE);
        assertThat(dto.getLogin()).isNull();
    }

    @Test
    void lookup_noAccount_blocked_returnsNoneAndBlockReason() {
        when(userRepository.findByPhone(eq(PHONE))).thenReturn(Optional.empty());
        when(eligibilityService.check(eq(PHONE), eq(null)))
                .thenReturn(VenueCustomerOrderEligibility.blocked(VenueCustomerOrderBlockReason.PAYMENT_ISSUE));

        VenueCustomerLookupDTO dto = service.lookupByPhone(RAW_PHONE);

        assertThat(dto.getAccountStatus()).isEqualTo(VenueCustomerAccountStatus.NONE);
        assertThat(dto.isOrderEligible()).isFalse();
        assertThat(dto.getBlockReason()).isEqualTo(VenueCustomerOrderBlockReason.PAYMENT_ISSUE);
    }

    @Test
    void lookup_phoneOnlyAccount_returnsPhoneOnlyStatus() {
        User user = new User()
                .setLogin(LOGIN)
                .setPhone(PHONE)
                .setFirstName("Ivan")
                .setLastName("Petrenko");
        when(userRepository.findByPhone(eq(PHONE))).thenReturn(Optional.of(user));
        when(eligibilityService.check(eq(PHONE), eq(LOGIN)))
                .thenReturn(VenueCustomerOrderEligibility.eligible());
        when(userDeliveryAddressBookService.getOrEmpty(eq(LOGIN)))
                .thenReturn(new UserDeliveryAddressBookDTO());

        VenueCustomerLookupDTO dto = service.lookupByPhone(RAW_PHONE);

        assertThat(dto.getAccountStatus()).isEqualTo(VenueCustomerAccountStatus.PHONE_ONLY);
        assertThat(dto.isOrderEligible()).isTrue();
        assertThat(dto.getLogin()).isEqualTo(LOGIN);
        assertThat(dto.getFirstName()).isEqualTo("Ivan");
    }

    @Test
    void lookup_completeAccount_returnsCompleteStatus() {
        User user = new User()
                .setLogin(LOGIN)
                .setPhone(PHONE)
                .setEmail("ivan@example.com")
                .setPassword("hashed")
                .setFirstName("Ivan")
                .setLastName("Petrenko");
        when(userRepository.findByPhone(eq(PHONE))).thenReturn(Optional.of(user));
        when(eligibilityService.check(eq(PHONE), eq(LOGIN)))
                .thenReturn(VenueCustomerOrderEligibility.eligible());
        when(userDeliveryAddressBookService.getOrEmpty(eq(LOGIN)))
                .thenReturn(new UserDeliveryAddressBookDTO());

        VenueCustomerLookupDTO dto = service.lookupByPhone(RAW_PHONE);

        assertThat(dto.getAccountStatus()).isEqualTo(VenueCustomerAccountStatus.COMPLETE);
    }
}
