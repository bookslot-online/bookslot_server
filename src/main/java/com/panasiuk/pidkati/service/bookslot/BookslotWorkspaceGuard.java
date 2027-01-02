package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class BookslotWorkspaceGuard {

    private static final Set<String> PLATFORM_ROLES = Set.of("ROLE_ADMIN", "ADMIN", "ROLE_SUPERADMIN", "SUPERADMIN");
    private static final Set<String> STAFF_ROLES = Set.of("ROLE_STAFF", "STAFF");

    private final UserRepository userRepository;

    public void assertCanAccessWorkspace(String workspaceId) {
        if (workspaceId == null || workspaceId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        User user = currentUser();
        if (isPlatformAdmin(user)) {
            return;
        }
        String bound = workspaceIdFromUser(user);
        if (bound == null || !bound.equals(workspaceId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "workspace_forbidden");
        }
    }

    public void assertCanManageCalendarIntegrations(String workspaceId) {
        assertCanAccessWorkspace(workspaceId);
        User user = currentUser();
        if (isPlatformAdmin(user)) {
            return;
        }
        if (hasStaffAuthority(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "calendar_staff_forbidden");
        }
    }

    public String workspaceIdFromUser(User user) {
        Map<String, Object> params = user.getParameters();
        if (params == null) {
            return null;
        }
        Object v = params.get("workspaceId");
        if (v == null) {
            v = params.get("bookslotWorkspaceId");
        }
        return v == null ? null : String.valueOf(v).trim();
    }

    /**
     * Platform admins may impersonate a tenant via {@code requestedWorkspaceId} (id or host label).
     * Salon users always stay on their bound workspace.
     */
    public String requireAccessibleWorkspaceId(String requestedWorkspaceId) {
        User user = currentUser();
        String requested = requestedWorkspaceId == null ? "" : requestedWorkspaceId.trim();
        if (isPlatformAdmin(user)) {
            if (!requested.isEmpty()) {
                assertCanAccessWorkspace(requested);
                return requested;
            }
            String bound = workspaceIdFromUser(user);
            if (bound == null || bound.isBlank()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found");
            }
            assertCanAccessWorkspace(bound);
            return bound;
        }
        String bound = workspaceIdFromUser(user);
        if (bound == null || bound.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found");
        }
        assertCanAccessWorkspace(bound);
        return bound;
    }

    public User requireCurrentUser() {
        return currentUser();
    }

    private User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null || auth.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "unauthorized");
        }
        return userRepository.findById(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "unauthorized"));
    }

    public boolean isPlatformAdmin(User user) {
        if (user.getRoles() != null) {
            for (String role : user.getRoles()) {
                if (PLATFORM_ROLES.contains(role) || PLATFORM_ROLES.contains("ROLE_" + role)) {
                    return true;
                }
            }
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) {
            for (GrantedAuthority g : auth.getAuthorities()) {
                String a = g.getAuthority();
                if (PLATFORM_ROLES.contains(a)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasStaffAuthority(User user) {
        if (user.getRoles() != null) {
            for (String role : user.getRoles()) {
                if (STAFF_ROLES.contains(role) || STAFF_ROLES.contains("ROLE_" + role)) {
                    return true;
                }
            }
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) {
            for (GrantedAuthority g : auth.getAuthorities()) {
                String a = g.getAuthority();
                if (STAFF_ROLES.contains(a)) {
                    return true;
                }
            }
        }
        return false;
    }
}
