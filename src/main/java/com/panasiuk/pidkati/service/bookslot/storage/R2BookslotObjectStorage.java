package com.panasiuk.pidkati.service.bookslot.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.InputStream;
import java.net.URI;

public class R2BookslotObjectStorage implements BookslotObjectStorage, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(R2BookslotObjectStorage.class);

    private final S3Client client;
    private final String bucket;
    private final String publicBaseUrl;

    public R2BookslotObjectStorage(
            String accountId,
            String accessKeyId,
            String secretAccessKey,
            String bucket,
            String publicBaseUrl,
            String endpoint) {
        String account = required(accountId, "R2_ACCOUNT_ID");
        String key = required(accessKeyId, "R2_ACCESS_KEY_ID");
        String secret = required(secretAccessKey, "R2_SECRET_ACCESS_KEY");
        this.bucket = required(bucket, "R2_BUCKET");
        this.publicBaseUrl = trimSlash(required(publicBaseUrl, "R2_PUBLIC_BASE_URL"));
        String resolvedEndpoint = blank(endpoint)
                ? "https://" + account + ".r2.cloudflarestorage.com"
                : trimSlash(endpoint);
        this.client = S3Client.builder()
                .endpointOverride(URI.create(resolvedEndpoint))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(key, secret)))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .chunkedEncodingEnabled(false)
                        .build())
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
        log.info("Bookslot media storage: Cloudflare R2 bucket {}", this.bucket);
    }

    @Override
    public void put(String key, InputStream body, long size, String contentType) {
        try {
            client.putObject(PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType(contentType)
                            .cacheControl("public, max-age=31536000, immutable")
                            .build(),
                    software.amazon.awssdk.core.sync.RequestBody.fromInputStream(body, size));
        } catch (SdkException ex) {
            log.warn("R2 upload failed for {}: {}", key, ex.getMessage());
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "upload_failed");
        }
    }

    @Override
    public Resource get(String key) {
        try {
            var response = client.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build());
            return new InputStreamResource(response);
        } catch (NoSuchKeyException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "file_not_found");
        } catch (SdkException ex) {
            log.warn("R2 read failed for {}: {}", key, ex.getMessage());
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "file_not_found");
        }
    }

    @Override
    public String publicUrl(String key) {
        return publicBaseUrl + "/" + key;
    }

    @Override
    public void close() {
        client.close();
    }

    private static String required(String value, String name) {
        if (blank(value)) {
            throw new IllegalStateException(name + " is required when bookslot.storage.provider=r2");
        }
        return value.trim();
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimSlash(String value) {
        String trimmed = value.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
