package com.panasiuk.pidkati.controller.users.crud;

import com.panasiuk.pidkati.config.WebMvcSliceTestConfig;
import com.panasiuk.pidkati.dto.users.UserDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserCRUDRestController.class)
@Import(WebMvcSliceTestConfig.class)
@WithMockUser(roles = "ADMIN")
class UserCRUDRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @TestFactory
    Stream<DynamicTest> testCreate() {
        return Stream.of(
            dynamicTest("Create user successfully", () -> {
                UserDTO userDTO = new UserDTO();
                userDTO.setLogin("newuser");
                userDTO.setEmail("new@example.com");
                userDTO.setPassword("password123");
                
                User savedUser = new User();
                savedUser.setLogin("newuser");
                
                when(userRepository.save(any(User.class))).thenReturn(savedUser);
                when(passwordEncoder.encode(any())).thenReturn("encodedPassword");
                
                mockMvc.perform(post("/api/v1/crud/users/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"newuser\",\"email\":\"new@example.com\",\"password\":\"password123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(content().string("newuser"));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testUpdate() {
        return Stream.of(
            dynamicTest("Update user successfully", () -> {
                User existingUser = new User();
                existingUser.setLogin("user1");
                existingUser.setEmail("old@example.com");
                
                User updatedUser = new User();
                updatedUser.setLogin("user1");
                
                when(userRepository.findById("user1")).thenReturn(Optional.of(existingUser));
                when(userRepository.save(any(User.class))).thenReturn(updatedUser);
                
                mockMvc.perform(post("/api/v1/crud/users/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"user1\",\"email\":\"new@example.com\"}"))
                    .andExpect(status().isOk())
                    .andExpect(content().string("user1"));
            }),
            dynamicTest("Throw exception when user not found", () -> {
                when(userRepository.findById("nonexistent")).thenReturn(Optional.empty());

                mockMvc.perform(post("/api/v1/crud/users/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"nonexistent\"}"))
                    .andExpect(status().isBadRequest());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testFindById() {
        return Stream.of(
            dynamicTest("Find user by ID successfully", () -> {
                User user = new User();
                user.setLogin("user1");
                user.setEmail("user@example.com");
                
                when(userRepository.findById("user1")).thenReturn(Optional.of(user));
                
                mockMvc.perform(get("/api/v1/crud/users/findById/user1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.login").value("user1"));
            }),
            dynamicTest("Throw exception when user not found", () -> {
                when(userRepository.findById("nonexistent")).thenReturn(Optional.empty());

                mockMvc.perform(get("/api/v1/crud/users/findById/nonexistent"))
                    .andExpect(status().isBadRequest());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testFindAll() {
        return Stream.of(
            dynamicTest("Find all users", () -> {
                User user1 = new User();
                user1.setLogin("user1");
                User user2 = new User();
                user2.setLogin("user2");
                
                when(userRepository.findAll()).thenReturn(List.of(user1, user2));
                
                mockMvc.perform(get("/api/v1/crud/users/findAll"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$.length()").value(2));
            }),
            dynamicTest("Return empty list when no users", () -> {
                when(userRepository.findAll()).thenReturn(List.of());
                
                mockMvc.perform(get("/api/v1/crud/users/findAll"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$.length()").value(0));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testDeleteById() {
        return Stream.of(
            dynamicTest("Delete user by ID successfully", () -> {
                mockMvc.perform(delete("/api/v1/crud/users/deleteById/user1"))
                    .andExpect(status().isOk());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testDeleteAllById() {
        return Stream.of(
            dynamicTest("Delete multiple users by IDs", () -> {
                mockMvc.perform(post("/api/v1/crud/users/deleteAllById")
                        .param("ids", "user1", "user2"))
                    .andExpect(status().isOk());
            })
        );
    }
}

