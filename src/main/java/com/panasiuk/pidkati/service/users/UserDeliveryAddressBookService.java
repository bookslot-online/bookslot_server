package com.panasiuk.pidkati.service.users;

import com.panasiuk.pidkati.dto.shop.DeliveryAddressDTO;
import com.panasiuk.pidkati.dto.users.UserDeliveryAddressBookDTO;
import com.panasiuk.pidkati.dto.users.UserDeliveryAddressEntryDTO;
import com.panasiuk.pidkati.model.shop.ShopDeliveryAddressSnapshot;
import com.panasiuk.pidkati.model.users.UserDeliveryAddressBook;
import com.panasiuk.pidkati.model.users.UserDeliveryAddressEntry;
import com.panasiuk.pidkati.repository.users.UserDeliveryAddressBookRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class UserDeliveryAddressBookService {

    static final int MAX_ADDRESSES = 100;

    private final UserDeliveryAddressBookRepository repository;

    public UserDeliveryAddressBookDTO getOrEmpty(String userLogin) {
        return repository
                .findById(userLogin)
                .map(book -> {
                    if (migrateLegacyIfNeeded(book)) {
                        repository.save(book);
                    }
                    return toDto(book);
                })
                .orElseGet(() -> new UserDeliveryAddressBookDTO().setProfileAddress(null).setRecentAddresses(new ArrayList<>()));
    }

    /** Updates the primary address shown on the account page. */
    public UserDeliveryAddressBookDTO savePrimaryAddress(String userLogin, DeliveryAddressDTO dto) {
        UserDeliveryAddressBook book = loadOrCreate(userLogin);
        if (migrateLegacyIfNeeded(book)) {
            repository.save(book);
        }
        List<UserDeliveryAddressEntry> list = mutableEntries(book);

        Optional<UserDeliveryAddressEntry> primaryOpt =
                list.stream().filter(UserDeliveryAddressEntry::isPrimary).findFirst();
        if (primaryOpt.isEmpty()) {
            return addAddress(userLogin, dto, true);
        }

        applyDto(primaryOpt.get(), dto);
        primaryOpt.get().setPrimary(true);
        book.setRecentAddresses(list);
        syncProfileAddress(book);
        return toDto(repository.save(book));
    }

    public UserDeliveryAddressBookDTO addAddress(String userLogin, DeliveryAddressDTO dto, Boolean primaryRequested) {
        UserDeliveryAddressBook book = loadOrCreate(userLogin);
        if (migrateLegacyIfNeeded(book)) {
            repository.save(book);
        }
        List<UserDeliveryAddressEntry> list = mutableEntries(book);

        if (list.size() >= MAX_ADDRESSES) {
            throw new ResponseStatusException(BAD_REQUEST, "Address limit reached");
        }

        boolean makePrimary = list.isEmpty() || Boolean.TRUE.equals(primaryRequested);
        UserDeliveryAddressEntry entry = newEntryFromDto(dto);
        if (makePrimary) {
            clearPrimaryFlags(list);
            entry.setPrimary(true);
        }
        list.add(0, entry);
        book.setRecentAddresses(list);
        syncProfileAddress(book);
        return toDto(repository.save(book));
    }

    public UserDeliveryAddressBookDTO updateAddress(
            String userLogin, String addressId, DeliveryAddressDTO dto, Boolean primaryRequested) {
        UserDeliveryAddressBook book = loadOrCreate(userLogin);
        if (migrateLegacyIfNeeded(book)) {
            repository.save(book);
        }
        List<UserDeliveryAddressEntry> list = mutableEntries(book);

        UserDeliveryAddressEntry entry = list.stream()
                .filter(e -> addressId.equals(e.getId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Address not found"));

        applyDto(entry, dto);

        if (list.size() == 1) {
            entry.setPrimary(true);
        } else if (Boolean.TRUE.equals(primaryRequested)) {
            clearPrimaryFlags(list);
            entry.setPrimary(true);
        } else if (entry.isPrimary()) {
            entry.setPrimary(true);
        }

        book.setRecentAddresses(list);
        syncProfileAddress(book);
        return toDto(repository.save(book));
    }

    public UserDeliveryAddressBookDTO deleteAddress(String userLogin, String addressId) {
        UserDeliveryAddressBook book = loadOrCreate(userLogin);
        if (migrateLegacyIfNeeded(book)) {
            repository.save(book);
        }
        List<UserDeliveryAddressEntry> list = mutableEntries(book);

        UserDeliveryAddressEntry removed = list.stream()
                .filter(e -> addressId.equals(e.getId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Address not found"));

        boolean wasPrimary = removed.isPrimary();
        list.removeIf(e -> addressId.equals(e.getId()));

        if (!list.isEmpty() && wasPrimary) {
            clearPrimaryFlags(list);
            list.get(0).setPrimary(true);
        }

        book.setRecentAddresses(list);
        syncProfileAddress(book);
        return toDto(repository.save(book));
    }

    /** Call after a successful shop order so MRU timestamps stay in sync. */
    public void recordAddressUsedForOrder(String userLogin, DeliveryAddressDTO dto) {
        UserDeliveryAddressBook book = loadOrCreate(userLogin);
        if (migrateLegacyIfNeeded(book)) {
            repository.save(book);
        }
        List<UserDeliveryAddressEntry> list = mutableEntries(book);
        String key = dedupeKey(dto);

        Optional<UserDeliveryAddressEntry> match =
                list.stream().filter(e -> dedupeKey(e).equals(key)).findFirst();
        if (match.isPresent()) {
            match.get().setLastUsedAt(Instant.now());
        } else if (list.size() < MAX_ADDRESSES) {
            UserDeliveryAddressEntry entry = newEntryFromDto(dto);
            if (list.isEmpty()) {
                entry.setPrimary(true);
            }
            list.add(0, entry);
            syncProfileAddress(book);
        }

        book.setRecentAddresses(list);
        repository.save(book);
    }

    private UserDeliveryAddressBook loadOrCreate(String userLogin) {
        return repository
                .findById(userLogin)
                .orElseGet(() -> new UserDeliveryAddressBook().setUserLogin(userLogin));
    }

    private boolean migrateLegacyIfNeeded(UserDeliveryAddressBook book) {
        List<UserDeliveryAddressEntry> list = mutableEntries(book);
        boolean anyPrimary = list.stream().anyMatch(UserDeliveryAddressEntry::isPrimary);
        boolean changed = false;

        if (!anyPrimary && !list.isEmpty()) {
            if (book.getProfileAddress() != null) {
                String profileKey = dedupeKeyFromSnapshot(book.getProfileAddress());
                if (list.stream().noneMatch(e -> dedupeKey(e).equals(profileKey))) {
                    list.get(0).setPrimary(true);
                } else {
                    list.stream()
                            .filter(e -> dedupeKey(e).equals(profileKey))
                            .findFirst()
                            .ifPresent(e -> e.setPrimary(true));
                }
            } else {
                list.get(0).setPrimary(true);
            }
            changed = true;
        }

        if (list.isEmpty() && book.getProfileAddress() != null) {
            UserDeliveryAddressEntry entry = entryFromSnapshot(book.getProfileAddress())
                    .setId(UUID.randomUUID().toString())
                    .setPrimary(true)
                    .setLastUsedAt(Instant.now());
            list.add(entry);
            changed = true;
        }

        ShopDeliveryAddressSnapshot beforeProfile = book.getProfileAddress();
        book.setRecentAddresses(list);
        syncProfileAddress(book);
        if (!snapshotsEqual(beforeProfile, book.getProfileAddress())) {
            changed = true;
        }
        return changed;
    }

    private static boolean snapshotsEqual(ShopDeliveryAddressSnapshot a, ShopDeliveryAddressSnapshot b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return dedupeKeyFromSnapshot(a).equals(dedupeKeyFromSnapshot(b));
    }

    private void syncProfileAddress(UserDeliveryAddressBook book) {
        List<UserDeliveryAddressEntry> list = book.getRecentAddresses();
        if (list == null || list.isEmpty()) {
            book.setProfileAddress(null);
            return;
        }

        UserDeliveryAddressEntry primary = list.stream()
                .filter(UserDeliveryAddressEntry::isPrimary)
                .findFirst()
                .orElse(list.get(0));

        if (!primary.isPrimary()) {
            clearPrimaryFlags(list);
            primary.setPrimary(true);
        }
        book.setProfileAddress(toSnapshot(fromEntry(primary)));
    }

    private UserDeliveryAddressBookDTO toDto(UserDeliveryAddressBook book) {
        UserDeliveryAddressBookDTO dto = new UserDeliveryAddressBookDTO();
        if (book.getProfileAddress() != null) {
            dto.setProfileAddress(toDto(book.getProfileAddress()));
        }
        List<UserDeliveryAddressEntryDTO> addresses = new ArrayList<>();
        if (book.getRecentAddresses() != null) {
            addresses = book.getRecentAddresses().stream()
                    .sorted(Comparator
                            .comparingInt((UserDeliveryAddressEntry e) -> e.isPrimary() ? 1 : 0)
                            .reversed()
                            .thenComparing(
                                    UserDeliveryAddressEntry::getLastUsedAt,
                                    Comparator.nullsLast(Comparator.reverseOrder())))
                    .map(this::entryToDto)
                    .collect(Collectors.toCollection(ArrayList::new));
        }
        dto.setRecentAddresses(addresses);
        return dto;
    }

    private static List<UserDeliveryAddressEntry> mutableEntries(UserDeliveryAddressBook book) {
        return book.getRecentAddresses() == null ? new ArrayList<>() : new ArrayList<>(book.getRecentAddresses());
    }

    private static void clearPrimaryFlags(List<UserDeliveryAddressEntry> list) {
        list.forEach(e -> e.setPrimary(false));
    }

    private UserDeliveryAddressEntry newEntryFromDto(DeliveryAddressDTO dto) {
        return new UserDeliveryAddressEntry()
                .setId(UUID.randomUUID().toString())
                .setLastUsedAt(Instant.now())
                .setLine1(trim(dto.getLine1()))
                .setLine2(emptyToNull(dto.getLine2()))
                .setCity(trim(dto.getCity()))
                .setPostalCode(trim(dto.getPostalCode()))
                .setCountry(defaultCountry(dto.getCountry()))
                .setNote(emptyToNull(dto.getNote()))
                .setLatitude(normalizeLat(dto.getLatitude()))
                .setLongitude(normalizeLng(dto.getLongitude()))
                .setPlaceId(emptyToNull(dto.getPlaceId()));
    }

    private static UserDeliveryAddressEntry entryFromSnapshot(ShopDeliveryAddressSnapshot s) {
        return new UserDeliveryAddressEntry()
                .setLine1(s.getLine1())
                .setLine2(s.getLine2())
                .setCity(s.getCity())
                .setPostalCode(s.getPostalCode())
                .setCountry(s.getCountry())
                .setNote(s.getNote())
                .setLatitude(s.getLatitude())
                .setLongitude(s.getLongitude())
                .setPlaceId(s.getPlaceId());
    }

    private static void applyDto(UserDeliveryAddressEntry entry, DeliveryAddressDTO dto) {
        entry.setLine1(trim(dto.getLine1()))
                .setLine2(emptyToNull(dto.getLine2()))
                .setCity(trim(dto.getCity()))
                .setPostalCode(trim(dto.getPostalCode()))
                .setCountry(defaultCountry(dto.getCountry()))
                .setNote(emptyToNull(dto.getNote()))
                .setLatitude(normalizeLat(dto.getLatitude()))
                .setLongitude(normalizeLng(dto.getLongitude()))
                .setPlaceId(emptyToNull(dto.getPlaceId()));
    }

    private static DeliveryAddressDTO fromEntry(UserDeliveryAddressEntry e) {
        DeliveryAddressDTO d = new DeliveryAddressDTO();
        d.setLine1(e.getLine1());
        d.setLine2(e.getLine2());
        d.setCity(e.getCity());
        d.setPostalCode(e.getPostalCode());
        d.setCountry(e.getCountry());
        d.setNote(e.getNote());
        d.setLatitude(e.getLatitude());
        d.setLongitude(e.getLongitude());
        d.setPlaceId(e.getPlaceId());
        return d;
    }

    private UserDeliveryAddressEntryDTO entryToDto(UserDeliveryAddressEntry e) {
        return new UserDeliveryAddressEntryDTO()
                .setId(e.getId())
                .setLastUsedAt(e.getLastUsedAt())
                .setLine1(e.getLine1())
                .setLine2(e.getLine2())
                .setCity(e.getCity())
                .setPostalCode(e.getPostalCode())
                .setCountry(e.getCountry())
                .setNote(e.getNote())
                .setLatitude(e.getLatitude())
                .setLongitude(e.getLongitude())
                .setPlaceId(e.getPlaceId())
                .setPrimary(e.isPrimary());
    }

    private DeliveryAddressDTO toDto(ShopDeliveryAddressSnapshot s) {
        DeliveryAddressDTO d = new DeliveryAddressDTO();
        d.setLine1(s.getLine1());
        d.setLine2(s.getLine2());
        d.setCity(s.getCity());
        d.setPostalCode(s.getPostalCode());
        d.setCountry(s.getCountry());
        d.setNote(s.getNote());
        d.setLatitude(s.getLatitude());
        d.setLongitude(s.getLongitude());
        d.setPlaceId(s.getPlaceId());
        return d;
    }

    private ShopDeliveryAddressSnapshot toSnapshot(DeliveryAddressDTO dto) {
        return new ShopDeliveryAddressSnapshot()
                .setLine1(trim(dto.getLine1()))
                .setLine2(emptyToNull(dto.getLine2()))
                .setCity(trim(dto.getCity()))
                .setPostalCode(trim(dto.getPostalCode()))
                .setCountry(defaultCountry(dto.getCountry()))
                .setNote(emptyToNull(dto.getNote()))
                .setLatitude(normalizeLat(dto.getLatitude()))
                .setLongitude(normalizeLng(dto.getLongitude()))
                .setPlaceId(emptyToNull(dto.getPlaceId()));
    }

    public static ShopDeliveryAddressSnapshot toSnapshotStatic(DeliveryAddressDTO dto) {
        return new ShopDeliveryAddressSnapshot()
                .setLine1(trim(dto.getLine1()))
                .setLine2(emptyToNull(dto.getLine2()))
                .setCity(trim(dto.getCity()))
                .setPostalCode(trim(dto.getPostalCode()))
                .setCountry(defaultCountry(dto.getCountry()))
                .setNote(emptyToNull(dto.getNote()))
                .setLatitude(normalizeLat(dto.getLatitude()))
                .setLongitude(normalizeLng(dto.getLongitude()))
                .setPlaceId(emptyToNull(dto.getPlaceId()));
    }

    public static ShopDeliveryAddressSnapshot toSnapshotOrNull(DeliveryAddressDTO dto) {
        if (dto == null || trim(dto.getLine1()).isEmpty()) {
            return null;
        }
        return toSnapshotStatic(dto);
    }

    private static String defaultCountry(String country) {
        String t = country == null ? "" : country.trim();
        return t.isEmpty() ? "CZ" : t;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static String emptyToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static Double normalizeLat(Double lat) {
        if (lat == null || !Double.isFinite(lat)) return null;
        if (lat < -90.0 || lat > 90.0) return null;
        return lat;
    }

    private static Double normalizeLng(Double lng) {
        if (lng == null || !Double.isFinite(lng)) return null;
        if (lng < -180.0 || lng > 180.0) return null;
        return lng;
    }

    private static String dedupeKeyFromSnapshot(ShopDeliveryAddressSnapshot s) {
        DeliveryAddressDTO d = new DeliveryAddressDTO();
        d.setLine1(s.getLine1());
        d.setLine2(s.getLine2());
        d.setCity(s.getCity());
        d.setPostalCode(s.getPostalCode());
        d.setCountry(s.getCountry());
        return dedupeKey(d);
    }

    private static String dedupeKey(DeliveryAddressDTO d) {
        return String.join(
                "|",
                trim(d.getLine1()).toLowerCase(Locale.ROOT),
                trim(d.getLine2()).toLowerCase(Locale.ROOT),
                trim(d.getCity()).toLowerCase(Locale.ROOT),
                trim(d.getPostalCode()).toLowerCase(Locale.ROOT),
                defaultCountry(d.getCountry()).toLowerCase(Locale.ROOT));
    }

    private static String dedupeKey(UserDeliveryAddressEntry e) {
        return String.join(
                "|",
                trim(e.getLine1()).toLowerCase(Locale.ROOT),
                trim(e.getLine2()).toLowerCase(Locale.ROOT),
                trim(e.getCity()).toLowerCase(Locale.ROOT),
                trim(e.getPostalCode()).toLowerCase(Locale.ROOT),
                defaultCountry(e.getCountry()).toLowerCase(Locale.ROOT));
    }
}
