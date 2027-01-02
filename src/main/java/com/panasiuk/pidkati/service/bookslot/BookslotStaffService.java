package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.StaffMemberDto;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class BookslotStaffService {

    private final UserRepository userRepository;
    private final BookslotWorkspaceGuard workspaceGuard;

    public List<StaffMemberDto> listForWorkspace(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return userRepository.findAll().stream()
                .filter(u -> workspaceId.equals(extractWorkspaceId(u)))
                .map(this::toDto)
                .toList();
    }

    private String extractWorkspaceId(User user) {
        Map<String, Object> params = user.getParameters();
        if (params == null) {
            return null;
        }
        Object id = params.get("workspaceId");
        if (id == null) {
            id = params.get("bookslotWorkspaceId");
        }
        return id != null ? Objects.toString(id) : null;
    }

    private StaffMemberDto toDto(User u) {
        String name = u.getLogin();
        if (u.getEmail() != null && !u.getEmail().isBlank()) {
            name = u.getLogin() != null ? u.getLogin() : u.getEmail();
        }
        return new StaffMemberDto()
                .setId(u.getId())
                .setLogin(u.getLogin())
                .setEmail(u.getEmail())
                .setRoles(u.getRoles())
                .setDisplayName(name);
    }
}