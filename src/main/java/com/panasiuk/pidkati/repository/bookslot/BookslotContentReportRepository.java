package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotContentReport;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BookslotContentReportRepository extends MongoRepository<BookslotContentReport, String> {
}
