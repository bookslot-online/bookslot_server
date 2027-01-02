package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.dto.shop.AddShopVenueShiftMemberRequestDTO;
import com.panasiuk.pidkati.dto.shop.ReplaceShopVenueShiftMemberRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopVenueShiftDTO;
import com.panasiuk.pidkati.dto.shop.ShopVenueShiftEventDTO;
import com.panasiuk.pidkati.dto.shop.ShopVenueShiftMemberDTO;
import com.panasiuk.pidkati.dto.shop.ShopVenueShiftStaffDTO;
import com.panasiuk.pidkati.dto.shop.StartShopVenueShiftRequestDTO;
import com.panasiuk.pidkati.model.shop.ShopVenueShift;
import com.panasiuk.pidkati.model.shop.ShopVenueShiftEvent;
import com.panasiuk.pidkati.model.shop.ShopVenueShiftMember;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.shop.ShopVenueShiftRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cashier shift lifecycle for a venue, scoped to the actor's shop city (one active shift per city).
 * The {@code members} list on a {@link ShopVenueShift} is the current-state view; the {@code events} list is
 * append-only and preserves the full work history, so replacing a member never erases their tenure.
 */
@Service
@RequiredArgsConstructor
public class ShopVenueShiftService {

    /** Operational roles selectable for a shift. {@code KITCHEN} is a free-form role string (no enum). */
    public static final List<String> SHIFT_STAFF_ROLES = List.of("COURIER", "VENUE", "KITCHEN");
    private static final Set<String> ALLOWED_ROLES = Set.copyOf(SHIFT_STAFF_ROLES);

    private final ShopVenueShiftRepository shiftRepository;
    private final ShopStaffCityService shopStaffCityService;
    private final UserRepository userRepository;

    /** Active shift for the actor's city, or {@code null} if none. */
    public ShopVenueShiftDTO getActiveShift(String actorLogin) {
        String cityId = shopStaffCityService.requireStaffCityId(actorLogin);
        return shiftRepository.findFirstByCityIdAndEndedAtIsNull(cityId)
                .map(this::toDto)
                .orElse(null);
    }

    /** Active shop staff (couriers / cashiers / cooks) available for the actor's city, sorted by name. */
    public List<ShopVenueShiftStaffDTO> listShiftStaff(String actorLogin) {
        String cityId = shopStaffCityService.requireStaffCityId(actorLogin);
        List<String> aliases = ShopCityAliases.aliasesForQuery(cityId);
        List<User> users = userRepository.findActiveStaffByRolesForShopCities(SHIFT_STAFF_ROLES, aliases);
        return users.stream()
                .map(u -> new ShopVenueShiftStaffDTO()
                        .setLogin(u.getLogin())
                        .setFirstName(u.getFirstName())
                        .setLastName(u.getLastName())
                        .setRoles(u.getRoles()))
                .sorted(Comparator.comparing(ShopVenueShiftStaffDTO::getLastName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ShopVenueShiftStaffDTO::getFirstName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ShopVenueShiftStaffDTO::getLogin, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Start a new shift for the actor's city. Rejects if a shift is already active. */
    public ShopVenueShiftDTO startShift(String actorLogin, StartShopVenueShiftRequestDTO req) {
        String cityId = shopStaffCityService.requireStaffCityId(actorLogin);
        if (shiftRepository.findFirstByCityIdAndEndedAtIsNull(cityId).isPresent()) {
            throw new IllegalStateException("A shift is already active for this venue");
        }
        Map<String, User> byLogin = loadUsers(req.getMembers().stream().map(StartShopVenueShiftRequestDTO.Member::getLogin).toList());
        LocalDateTime now = LocalDateTime.now();
        ShopVenueShift shift = new ShopVenueShift()
                .setCityId(cityId)
                .setStartedByLogin(actorLogin)
                .setStartedAt(now);
        shift.getEvents().add(event("START", null, null, now, actorLogin, null));
        for (StartShopVenueShiftRequestDTO.Member m : req.getMembers()) {
            requireAllowedRole(m.getRole());
            User u = byLogin.get(m.getLogin());
            if (u == null) {
                throw new IllegalArgumentException("Unknown staff login: " + m.getLogin());
            }
            shift.getMembers().add(memberFrom(u, m.getRole(), now));
            shift.getEvents().add(event("ADD", u.getLogin(), m.getRole(), now, actorLogin, null));
        }
        return toDto(shiftRepository.save(shift));
    }

    /** End the active shift for the actor's city. */
    public ShopVenueShiftDTO endShift(String actorLogin) {
        ShopVenueShift shift = requireActiveShift(actorLogin);
        LocalDateTime now = LocalDateTime.now();
        shift.setEndedAt(now);
        shift.setEndedByLogin(actorLogin);
        for (ShopVenueShiftMember m : shift.getMembers()) {
            if (m.getRemovedAt() == null) {
                m.setRemovedAt(now);
            }
        }
        shift.getEvents().add(event("END", null, null, now, actorLogin, null));
        return toDto(shiftRepository.save(shift));
    }

    /** Add a member to the active shift. */
    public ShopVenueShiftDTO addMember(String actorLogin, AddShopVenueShiftMemberRequestDTO req) {
        requireAllowedRole(req.getRole());
        ShopVenueShift shift = requireActiveShift(actorLogin);
        User u = userRepository.findById(req.getLogin())
                .orElseThrow(() -> new IllegalArgumentException("Unknown staff login: " + req.getLogin()));
        if (shift.getMembers().stream().anyMatch(m -> m.getLogin().equals(req.getLogin()) && m.getRemovedAt() == null)) {
            throw new IllegalStateException("Member already on shift: " + req.getLogin());
        }
        LocalDateTime now = LocalDateTime.now();
        shift.getMembers().add(memberFrom(u, req.getRole(), now));
        shift.getEvents().add(event("ADD", u.getLogin(), req.getRole(), now, actorLogin, null));
        return toDto(shiftRepository.save(shift));
    }

    /** Remove a member from the active shift. */
    public ShopVenueShiftDTO removeMember(String actorLogin, String memberLogin) {
        ShopVenueShift shift = requireActiveShift(actorLogin);
        ShopVenueShiftMember m = requireActiveMember(shift, memberLogin);
        LocalDateTime now = LocalDateTime.now();
        m.setRemovedAt(now);
        shift.getEvents().add(event("REMOVE", m.getLogin(), m.getRole(), now, actorLogin, null));
        return toDto(shiftRepository.save(shift));
    }

    /** Replace a member with another staff member of the same role; the original tenure is preserved in events. */
    public ShopVenueShiftDTO replaceMember(String actorLogin, String memberLogin, ReplaceShopVenueShiftMemberRequestDTO req) {
        requireAllowedRole(req.getRole());
        ShopVenueShift shift = requireActiveShift(actorLogin);
        ShopVenueShiftMember old = requireActiveMember(shift, memberLogin);
        User u = userRepository.findById(req.getNewLogin())
                .orElseThrow(() -> new IllegalArgumentException("Unknown staff login: " + req.getNewLogin()));
        LocalDateTime now = LocalDateTime.now();
        old.setRemovedAt(now);
        old.setReplacedByLogin(req.getNewLogin());
        shift.getMembers().add(memberFrom(u, req.getRole(), now));
        shift.getEvents().add(event("REMOVE", old.getLogin(), old.getRole(), now, actorLogin, req.getNewLogin()));
        shift.getEvents().add(event("ADD", u.getLogin(), req.getRole(), now, actorLogin, null));
        return toDto(shiftRepository.save(shift));
    }

    private ShopVenueShift requireActiveShift(String actorLogin) {
        String cityId = shopStaffCityService.requireStaffCityId(actorLogin);
        return shiftRepository.findFirstByCityIdAndEndedAtIsNull(cityId)
                .orElseThrow(() -> new IllegalStateException("No active shift for this venue"));
    }

    private ShopVenueShiftMember requireActiveMember(ShopVenueShift shift, String login) {
        return shift.getMembers().stream()
                .filter(m -> m.getLogin().equals(login) && m.getRemovedAt() == null)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Member not on shift: " + login));
    }

    private Map<String, User> loadUsers(List<String> logins) {
        return userRepository.findAllById(logins).stream()
                .collect(Collectors.toMap(User::getLogin, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    private static void requireAllowedRole(String role) {
        if (role == null || !ALLOWED_ROLES.contains(role)) {
            throw new IllegalArgumentException("Unsupported shift role: " + role);
        }
    }

    private static ShopVenueShiftMember memberFrom(User u, String role, LocalDateTime addedAt) {
        return new ShopVenueShiftMember()
                .setLogin(u.getLogin())
                .setFirstName(u.getFirstName())
                .setLastName(u.getLastName())
                .setRole(role)
                .setAddedAt(addedAt);
    }

    private static ShopVenueShiftEvent event(String type, String login, String role, LocalDateTime at, String byLogin, String replacedByLogin) {
        return new ShopVenueShiftEvent()
                .setType(type)
                .setLogin(login)
                .setRole(role)
                .setAt(at)
                .setByLogin(byLogin)
                .setReplacedByLogin(replacedByLogin);
    }

    private ShopVenueShiftDTO toDto(ShopVenueShift s) {
        List<ShopVenueShiftMemberDTO> members = s.getMembers().stream().map(this::toMemberDto).toList();
        List<ShopVenueShiftEventDTO> events = s.getEvents().stream().map(this::toEventDto).toList();
        return new ShopVenueShiftDTO()
                .setId(s.getId())
                .setCityId(s.getCityId())
                .setStartedByLogin(s.getStartedByLogin())
                .setStartedAt(s.getStartedAt())
                .setEndedAt(s.getEndedAt())
                .setEndedByLogin(s.getEndedByLogin())
                .setMembers(members)
                .setEvents(events);
    }

    private ShopVenueShiftMemberDTO toMemberDto(ShopVenueShiftMember m) {
        return new ShopVenueShiftMemberDTO()
                .setLogin(m.getLogin())
                .setFirstName(m.getFirstName())
                .setLastName(m.getLastName())
                .setRole(m.getRole())
                .setAddedAt(m.getAddedAt())
                .setRemovedAt(m.getRemovedAt())
                .setReplacedByLogin(m.getReplacedByLogin());
    }

    private ShopVenueShiftEventDTO toEventDto(ShopVenueShiftEvent e) {
        return new ShopVenueShiftEventDTO()
                .setType(e.getType())
                .setLogin(e.getLogin())
                .setRole(e.getRole())
                .setAt(e.getAt())
                .setByLogin(e.getByLogin())
                .setReplacedByLogin(e.getReplacedByLogin());
    }

    /** Role labels used by the frontend, in display order. Kept here so the backend stays the source of truth. */
    public static List<String> shiftStaffRoles() {
        return new ArrayList<>(SHIFT_STAFF_ROLES);
    }
}
