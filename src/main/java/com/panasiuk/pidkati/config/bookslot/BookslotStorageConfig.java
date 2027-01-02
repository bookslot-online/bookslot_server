package com.panasiuk.pidkati.config.bookslot;

import com.panasiuk.pidkati.service.bookslot.storage.BookslotObjectStorage;
import com.panasiuk.pidkati.service.bookslot.storage.LocalDiskBookslotObjectStorage;
import com.panasiuk.pidkati.service.bookslot.storage.R2BookslotObjectStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BookslotStorageConfig {

    @Bean
    @ConditionalOnProperty(name = "bookslot.storage.provider", havingValue = "local", matchIfMissing = true)
    public BookslotObjectStorage localBookslotObjectStorage(
            @Value("${bookslot.storage.local-dir:./data/bookslot-uploads}") String uploadDir) {
        return new LocalDiskBookslotObjectStorage(uploadDir);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "bookslot.storage.provider", havingValue = "r2")
    public R2BookslotObjectStorage r2BookslotObjectStorage(
            @Value("${bookslot.storage.r2.account-id:}") String accountId,
            @Value("${bookslot.storage.r2.access-key-id:}") String accessKeyId,
            @Value("${bookslot.storage.r2.secret-access-key:}") String secretAccessKey,
            @Value("${bookslot.storage.r2.bucket:}") String bucket,
            @Value("${bookslot.storage.r2.public-base-url:}") String publicBaseUrl,
            @Value("${bookslot.storage.r2.endpoint:}") String endpoint) {
        return new R2BookslotObjectStorage(accountId, accessKeyId, secretAccessKey, bucket, publicBaseUrl, endpoint);
    }
}
