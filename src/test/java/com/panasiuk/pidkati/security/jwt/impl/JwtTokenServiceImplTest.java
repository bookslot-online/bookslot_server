package com.panasiuk.pidkati.security.jwt.impl;

import com.panasiuk.pidkati.model.users.User;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

@SpringBootTest
@TestPropertySource(properties = {
    "app.jwt.secret=test-secret-key-that-is-at-least-32-characters-long-for-hs256",
    "app.jwt.access-ttl-seconds=3600"
})
class JwtTokenServiceImplTest {

    @Autowired
    private JwtTokenServiceImpl jwtTokenService;

    @TestFactory
    Stream<DynamicTest> testGenerateAccessToken() {
        return Stream.of(
            dynamicTest("Generate token without device ID", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                user.setFirstName("John");
                user.setLastName("Doe");
                
                String token = jwtTokenService.generateAccessToken(user);
                
                assertNotNull(token);
                assertFalse(token.isEmpty());
                assertEquals("user1", jwtTokenService.getLogin(token));
            }),
            dynamicTest("Generate token with device ID", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user, "device123");
                
                assertNotNull(token);
                assertEquals("user1", jwtTokenService.getLogin(token));
                assertEquals("device123", jwtTokenService.getDeviceId(token));
            }),
            dynamicTest("Generate token with blank device ID", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user, "   ");
                
                assertNotNull(token);
                assertNull(jwtTokenService.getDeviceId(token));
            }),
            dynamicTest("Token contains user roles", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER", "ADMIN"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user);
                List<String> roles = jwtTokenService.getRoles(token);
                
                assertTrue(roles.contains("USER"));
                assertTrue(roles.contains("ADMIN"));
            }),
            dynamicTest("Token is valid after generation", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user);
                
                assertTrue(jwtTokenService.isValid(token));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testIsValid() {
        return Stream.of(
            dynamicTest("Return true for valid token", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user);
                
                assertTrue(jwtTokenService.isValid(token));
            }),
            dynamicTest("Return false for invalid token", () -> {
                assertFalse(jwtTokenService.isValid("invalid.token.here"));
            }),
            dynamicTest("Reject null token with ConstraintViolationException", () -> {
                assertThrows(jakarta.validation.ConstraintViolationException.class,
                    () -> jwtTokenService.isValid(null));
            }),
            dynamicTest("Reject empty token with ConstraintViolationException", () -> {
                assertThrows(jakarta.validation.ConstraintViolationException.class,
                    () -> jwtTokenService.isValid(""));
            }),
            dynamicTest("Return false for malformed token", () -> {
                assertFalse(jwtTokenService.isValid("not.a.valid.jwt.token"));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testGetLogin() {
        return Stream.of(
            dynamicTest("Extract login from token", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user);
                
                assertEquals("user1", jwtTokenService.getLogin(token));
            }),
            dynamicTest("Extract login with special characters", () -> {
                User user = new User();
                user.setLogin("user_123");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user);
                
                assertEquals("user_123", jwtTokenService.getLogin(token));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testGetRoles() {
        return Stream.of(
            dynamicTest("Extract single role from token", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user);
                List<String> roles = jwtTokenService.getRoles(token);
                
                assertEquals(1, roles.size());
                assertTrue(roles.contains("USER"));
            }),
            dynamicTest("Extract multiple roles from token", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER", "ADMIN", "MODERATOR"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user);
                List<String> roles = jwtTokenService.getRoles(token);
                
                assertEquals(3, roles.size());
                assertTrue(roles.contains("USER"));
                assertTrue(roles.contains("ADMIN"));
                assertTrue(roles.contains("MODERATOR"));
            }),
            dynamicTest("Return empty list when no roles", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of());
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user);
                List<String> roles = jwtTokenService.getRoles(token);
                
                assertTrue(roles.isEmpty());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testGetDeviceId() {
        return Stream.of(
            dynamicTest("Extract device ID from token", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user, "device123");
                
                assertEquals("device123", jwtTokenService.getDeviceId(token));
            }),
            dynamicTest("Return null when device ID not present", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user);
                
                assertNull(jwtTokenService.getDeviceId(token));
            }),
            dynamicTest("Return null for blank device ID", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                user.setRoles(List.of("USER"));
                user.setActive(true);
                
                String token = jwtTokenService.generateAccessToken(user, "   ");
                
                assertNull(jwtTokenService.getDeviceId(token));
            })
        );
    }
}

