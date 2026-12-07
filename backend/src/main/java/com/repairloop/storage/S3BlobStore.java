package com.repairloop.storage;

import java.io.InputStream;
import java.net.URI;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;

import com.repairloop.config.AppProperties;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Stores files in an S3-compatible bucket (AWS S3, Cloudflare R2, MinIO), so any number of
 * API instances share the same uploads and redeploys lose nothing. Credentials come from the
 * standard AWS chain: AWS_ACCESS_KEY_ID / AWS_SECRET_ACCESS_KEY, a profile, or an instance role.
 */
public class S3BlobStore implements BlobStore, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(S3BlobStore.class);

    private final S3Client s3;
    private final String bucket;
    private final String prefix;

    public S3BlobStore(S3Client s3, String bucket, String prefix) {
        this.s3 = s3;
        this.bucket = bucket;
        this.prefix = prefix == null ? "" : prefix;
    }

    public static S3BlobStore create(AppProperties.S3 cfg) {
        if (cfg == null || cfg.bucket() == null || cfg.bucket().isBlank()) {
            throw new IllegalStateException("UPLOAD_STORAGE=s3 needs S3_BUCKET to be set");
        }
        var builder = S3Client.builder().region(Region.of(cfg.region()));
        if (cfg.endpoint() != null && !cfg.endpoint().isBlank()) {
            builder.endpointOverride(URI.create(cfg.endpoint())).forcePathStyle(true);
        }
        log.info("Uploads are stored in S3 bucket '{}'{}", cfg.bucket(),
                cfg.endpoint() == null || cfg.endpoint().isBlank() ? "" : " at " + cfg.endpoint());
        return new S3BlobStore(builder.build(), cfg.bucket(), cfg.prefix());
    }

    @Override
    public void put(String name, InputStream content, long size, String contentType) {
        s3.putObject(PutObjectRequest.builder().bucket(bucket).key(prefix + name).contentType(contentType).build(),
                RequestBody.fromInputStream(content, size));
    }

    @Override
    public Optional<Resource> get(String name) {
        try {
            var stream = s3.getObject(GetObjectRequest.builder().bucket(bucket).key(prefix + name).build());
            return Optional.of(new InputStreamResource(stream));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        }
    }

    @Override
    public void close() {
        s3.close();
    }
}
