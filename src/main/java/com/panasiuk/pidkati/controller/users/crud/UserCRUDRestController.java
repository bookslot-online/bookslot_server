package com.panasiuk.pidkati.controller.users.crud;

import com.panasiuk.pidkati.dto.users.UserDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/crud/users")
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN')")
public class UserCRUDRestController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AvailabilityCheckCache availabilityCheckCache;

    @PostMapping("/create")
    public String create(@RequestBody UserDTO userDTO) {
        User user = userDTO.register(passwordEncoder);
        User saved = userRepository.save(user);
        availabilityCheckCache.markUserTaken(saved);
        return saved.getLogin();
    }

    @PostMapping("/update")
    public String update(@RequestBody UserDTO userDTO) {
        User currentUser = userRepository.findById(userDTO.getLogin()).orElseThrow(() -> new IllegalStateException("Cannot find user for ID: " + userDTO.getLogin()));
        User before = identifierSnapshot(currentUser);

        User saved = userRepository.save(userDTO.merge(currentUser));
        availabilityCheckCache.syncUserIdentifiers(before, saved);
        return saved.getLogin();
    }

    @GetMapping("/findById/{id}")
    public UserDTO findById(@PathVariable("id") String id) {
        return UserDTO.fromEntity(userRepository.findById(id).orElseThrow(() -> new IllegalStateException("Cannot find user for ID: " + id)));
    }

    @GetMapping("/findAll")
    public List<UserDTO> findAll() {
        return userRepository.findAll().stream().map(UserDTO::fromEntity).toList();
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteById(@PathVariable("id") String id) {
        userRepository.findById(id).ifPresent(user -> {
            availabilityCheckCache.evictUser(user);
            userRepository.deleteById(id);
        });
    }

    @PostMapping("/deleteAllById")
    public void deleteAllById(@RequestParam List<String> ids) {
        for (String id : ids) {
            userRepository.findById(id).ifPresent(user -> {
                availabilityCheckCache.evictUser(user);
                userRepository.deleteById(id);
            });
        }
    }

    private static User identifierSnapshot(User user) {
        return new User()
            .setLogin(user.getLogin())
            .setEmail(user.getEmail())
            .setPhone(user.getPhone());
    }

}
