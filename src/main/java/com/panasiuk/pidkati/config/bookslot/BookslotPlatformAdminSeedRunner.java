package com.panasiuk.pidkati.config.bookslot;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.users.UserAccountStatus;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;

/** Dev-only platform admin with no salon — reproduces the sites/account gate. */
@Component
@Profile("dev")
@Order(101)
@RequiredArgsConstructor
@Slf4j
public class BookslotPlatformAdminSeedRunner implements ApplicationRunner {

    static final String LOGIN = "bookslot_super";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${bookslot.seed.staff-password:demo123}")
    private String staffPassword;

    @Override
    public void run(ApplicationArguments args) {
        User user = userRepository.findById(LOGIN).orElseGet(User::new);
        user.setLogin(LOGIN)
                .setEmail("super@bookslot.demo")
                .setFirstName("Denys")
                .setLastName("Super Admin")
                .setPhone("+420777000222")
                .setPassword(passwordEncoder.encode(staffPassword))
                .setLocale("uk")
                .setZoneId("Europe/Prague")
                .setActive(true)
                .setAccountStatus(UserAccountStatus.ACTIVE)
                .setRoles(List.of("SUPERADMIN"))
                .setParameters(new HashMap<>());
        UserPasswordCredentials.enable(user);
        userRepository.save(user);
        log.info("Seeded bookslot platform admin '{}' with no workspace.", LOGIN);
    }
}
