package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserEmailLookupTest {

    @Mock
    private UserRepository userRepository;

    private UserEmailLookup userEmailLookup;

    @BeforeEach
    void setUp() {
        userEmailLookup = new UserEmailLookup(userRepository);
    }

    @Test
    void findsGmailAccountDespiteDotsAndPlus() {
        User user = new User().setLogin("ab").setEmail("ab@gmail.com");
        when(userRepository.findByCanonicalEmail("ab@gmail.com")).thenReturn(Optional.of(user));

        Optional<User> found = userEmailLookup.findAccount("a.b+tag@googlemail.com");

        assertTrue(found.isPresent());
        assertEquals(user, found.get());
    }

    @Test
    void takenIsTrueForGooglemailAlias() {
        User user = new User().setLogin("ab").setEmail("ab@gmail.com");
        when(userRepository.findByCanonicalEmail("ab@gmail.com")).thenReturn(Optional.of(user));

        assertTrue(userEmailLookup.taken("a.b+tag@googlemail.com"));
    }

    @Test
    void forStorageStripsGmailDots() {
        assertEquals("ab@gmail.com", userEmailLookup.forStorage("a.b+tag@googlemail.com"));
    }

    @Test
    void findAccountBlankReturnsEmpty() {
        Optional<User> found = userEmailLookup.findAccount("   ");

        assertFalse(found.isPresent());
        verifyNoInteractions(userRepository);
    }
}
