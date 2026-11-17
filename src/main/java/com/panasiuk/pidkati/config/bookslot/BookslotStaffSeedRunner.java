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
import java.util.Map;

/**
 * Dev-only staff login for bookslot admin. Never rely on default password in production.
 */
@Component
@Profile("dev")
@Order(100)
@RequiredArgsConstructor
@Slf4j
public class BookslotStaffSeedRunner implements ApplicationRunner {

    private static final String WORKSPACE_ID = "ws_oksananails";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${bookslot.seed.staff-login:bookslot_owner}")
    private String staffLogin;

    @Value("${bookslot.seed.staff-password:demo123}")
    private String staffPassword;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.findById(staffLogin).isPresent()) {
            return;
        }
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("workspaceId", WORKSPACE_ID);
        parameters.put("bookslotWorkspaceId", WORKSPACE_ID);

        User user = new User()
                .setLogin(staffLogin)
                .setEmail("owner@oksananails.demo")
                .setFirstName("Oksana")
                .setLastName("Owner")
                .setPhone("+420777000111")
                .setPassword(passwordEncoder.encode(staffPassword))
                .setLocale("cs")
                .setZoneId("Europe/Prague")
                .setActive(true)
                .setAccountStatus(UserAccountStatus.ACTIVE)
                .setRoles(List.of("SALON_OWNER"))
                .setParameters(parameters);

        UserPasswordCredentials.enable(user);
        userRepository.save(user);
        log.info(
                "Seeded bookslot staff user '{}' (workspace {}). Dev password from bookslot.seed.staff-password — change in prod.",
                staffLogin,
                WORKSPACE_ID);
    }
}