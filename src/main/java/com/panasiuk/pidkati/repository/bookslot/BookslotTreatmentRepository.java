package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface BookslotTreatmentRepository extends MongoRepository<BookslotTreatment, String> {
    List<BookslotTreatment> findByWorkspaceIdAndPublishedTrueOrderBySortIndexAsc(String workspaceId);

    List<BookslotTreatment> findByWorkspaceIdOrderBySortIndexAsc(String workspaceId);

    void deleteByWorkspaceId(String workspaceId);
}