package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotTranslationJob;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BookslotTranslationJobRepository extends MongoRepository<BookslotTranslationJob, String> {
}
