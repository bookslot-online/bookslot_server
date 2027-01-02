package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPortfolioAsset;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface BookslotPortfolioAssetRepository extends MongoRepository<BookslotPortfolioAsset, String> {
    List<BookslotPortfolioAsset> findByWorkspaceIdAndPublishedTrueOrderBySortIndexAsc(String workspaceId);

    List<BookslotPortfolioAsset> findByWorkspaceIdOrderBySortIndexAsc(String workspaceId);

    void deleteByWorkspaceId(String workspaceId);
}