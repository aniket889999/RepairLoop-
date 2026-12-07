package com.repairloop.storage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.repairloop.config.AppProperties;

/** Chooses the upload store from {@code app.upload.storage} ({@code UPLOAD_STORAGE}): local or s3. */
@Configuration
public class StorageConfig {

    @Bean
    public BlobStore blobStore(AppProperties props) throws IOException {
        AppProperties.Upload cfg = props.upload();
        String kind = cfg.storage() == null ? "local" : cfg.storage().trim().toLowerCase(Locale.ROOT);
        return switch (kind) {
            case "s3" -> S3BlobStore.create(cfg.s3());
            case "local" -> new LocalBlobStore(Path.of(cfg.dir()));
            default -> throw new IllegalStateException("UPLOAD_STORAGE must be 'local' or 's3', not '" + kind + "'");
        };
    }
}
