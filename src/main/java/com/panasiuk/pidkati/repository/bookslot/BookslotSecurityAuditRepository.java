package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotSecurityAuditEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BookslotSecurityAuditRepository extends MongoRepository<BookslotSecurityAuditEvent, String> {
}
