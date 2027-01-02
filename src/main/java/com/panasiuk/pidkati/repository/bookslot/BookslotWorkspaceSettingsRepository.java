package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceSettings;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BookslotWorkspaceSettingsRepository extends MongoRepository<BookslotWorkspaceSettings, String> {
    void deleteByWorkspaceId(String workspaceId);
}