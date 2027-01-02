package com.panasiuk.pidkati.repository.shop;

import com.panasiuk.pidkati.model.shop.ShopVenueShift;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ShopVenueShiftRepository extends MongoRepository<ShopVenueShift, String> {

    /** The currently active shift for a city, if any ({@code endedAt == null}). */
    Optional<ShopVenueShift> findFirstByCityIdAndEndedAtIsNull(String cityId);

    /** Shifts where the given login appears in {@code members} (any role / tenure). */
    List<ShopVenueShift> findByMembersLogin(String login);

    /**
     * Shifts that overlap {@code [from, to]}: started on/before {@code to}, and either still open
     * or ended on/after {@code from}.
     */
    @Query("{ 'startedAt': { $lte: ?1 }, $or: [ { 'endedAt': null }, { 'endedAt': { $gte: ?0 } } ] }")
    List<ShopVenueShift> findOverlappingPeriod(LocalDateTime from, LocalDateTime to);
}
