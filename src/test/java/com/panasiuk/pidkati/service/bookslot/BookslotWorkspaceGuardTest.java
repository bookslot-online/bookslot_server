package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotWorkspaceGuardTest {

    @Mock
    private UserRepository userRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void salonOwnerCannotAccessAnotherWorkspace() {
        User owner = new User().setLogin("maria").setParameters(Map.of("workspaceId", "ws_a"));
        when(userRepository.findById("maria")).thenReturn(Optional.of(owner));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("maria", "n", List.of(new SimpleGrantedAuthority("ROLE_SALON_OWNER"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> guard.assertCanAccessWorkspace("ws_b"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("workspace_forbidden", ex.getReason());
    }

    @Test
    void salonOwnerCanAccessBoundWorkspace() {
        User owner = new User().setLogin("maria").setParameters(Map.of("workspaceId", "ws_a"));
        when(userRepository.findById("maria")).thenReturn(Optional.of(owner));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("maria", "n", List.of(new SimpleGrantedAuthority("ROLE_SALON_OWNER"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        assertDoesNotThrow(() -> guard.assertCanAccessWorkspace("ws_a"));
    }

    @Test
    void platformAdminCanAccessAnyWorkspace() {
        User admin = new User().setLogin("admin").setRoles(List.of("ADMIN"));
        when(userRepository.findById("admin")).thenReturn(Optional.of(admin));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", "n", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        new BookslotWorkspaceGuard(userRepository).assertCanAccessWorkspace("ws_other");
    }

    @Test
    void platformSuperAdminCanAccessAnyWorkspace() {
        User admin = new User().setLogin("super").setRoles(List.of("SUPERADMIN"));
        when(userRepository.findById("super")).thenReturn(Optional.of(admin));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("super", "n", List.of(new SimpleGrantedAuthority("ROLE_SUPERADMIN"))));
        new BookslotWorkspaceGuard(userRepository).assertCanAccessWorkspace("ws_other");
    }

    @Test
    void blankWorkspaceIsRequired() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("maria", "n", List.of(new SimpleGrantedAuthority("ROLE_SALON_OWNER"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> guard.assertCanAccessWorkspace(""));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("workspace_required", ex.getReason());
    }

    @Test
    void platformAdminUsesRequestedWorkspaceWhenUserHasNone() {
        User admin = new User().setLogin("super").setRoles(List.of("SUPERADMIN"));
        when(userRepository.findById("super")).thenReturn(Optional.of(admin));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("super", "n", List.of(new SimpleGrantedAuthority("ROLE_SUPERADMIN"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        assertEquals("ws_katka-nails-cz", guard.requireAccessibleWorkspaceId("ws_katka-nails-cz"));
        assertEquals("katka-nails-cz", guard.requireAccessibleWorkspaceId("katka-nails-cz"));
    }

    @Test
    void platformAdminWithoutRequestedOrBoundWorkspaceIsNotFound() {
        User admin = new User().setLogin("super").setRoles(List.of("SUPERADMIN"));
        when(userRepository.findById("super")).thenReturn(Optional.of(admin));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("super", "n", List.of(new SimpleGrantedAuthority("ROLE_SUPERADMIN"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> guard.requireAccessibleWorkspaceId("  "));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("workspace_not_found", ex.getReason());
    }

    @Test
    void salonOwnerIgnoresRequestedWorkspaceAndUsesBound() {
        User owner = new User().setLogin("maria").setParameters(Map.of("workspaceId", "ws_a"));
        when(userRepository.findById("maria")).thenReturn(Optional.of(owner));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("maria", "n", List.of(new SimpleGrantedAuthority("ROLE_SALON_OWNER"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        assertEquals("ws_a", guard.requireAccessibleWorkspaceId("ws_other"));
    }

    @Test
    void missingAuthIsUnauthorized() {
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> guard.assertCanAccessWorkspace("ws_a"));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        assertEquals("unauthorized", ex.getReason());
    }

    @Test
    void staffCannotManageCalendarIntegrations() {
        User staff = new User().setLogin("staff").setParameters(Map.of("workspaceId", "ws_a"));
        when(userRepository.findById("staff")).thenReturn(Optional.of(staff));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("staff", "n", List.of(new SimpleGrantedAuthority("ROLE_STAFF"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class, () -> guard.assertCanManageCalendarIntegrations("ws_a"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("calendar_staff_forbidden", ex.getReason());
    }

    @Test
    void staffAuthorityWithoutRolePrefixCannotManageCalendarIntegrations() {
        User staff = new User().setLogin("staff").setRoles(List.of("STAFF"))
                .setParameters(Map.of("workspaceId", "ws_a"));
        when(userRepository.findById("staff")).thenReturn(Optional.of(staff));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("staff", "n", List.of(new SimpleGrantedAuthority("STAFF"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class, () -> guard.assertCanManageCalendarIntegrations("ws_a"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("calendar_staff_forbidden", ex.getReason());
    }

    @Test
    void salonOwnerCanManageCalendarIntegrations() {
        User owner = new User().setLogin("maria").setParameters(Map.of("workspaceId", "ws_a"));
        when(userRepository.findById("maria")).thenReturn(Optional.of(owner));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("maria", "n", List.of(new SimpleGrantedAuthority("ROLE_SALON_OWNER"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        assertDoesNotThrow(() -> guard.assertCanManageCalendarIntegrations("ws_a"));
    }

    @Test
    void platformAdminCanManageCalendarIntegrationsEvenWithStaffAuthority() {
        User admin = new User().setLogin("admin").setRoles(List.of("ADMIN"));
        when(userRepository.findById("admin")).thenReturn(Optional.of(admin));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin",
                        "n",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_STAFF"))));
        BookslotWorkspaceGuard guard = new BookslotWorkspaceGuard(userRepository);
        assertDoesNotThrow(() -> guard.assertCanManageCalendarIntegrations("ws_other"));
    }
}
