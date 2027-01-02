package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface BookslotCalendarConnectionRepository extends MongoRepository<BookslotCalendarConnection, String> {

    Optional<BookslotCalendarConnection> findByGoogleChannelId(String googleChannelId);
}
