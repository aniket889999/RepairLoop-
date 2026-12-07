package com.repairloop.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;

/** Stores files in a directory on the API server (fine for one instance with a persistent volume). */
public class LocalBlobStore implements BlobStore {

    private final Path root;

    public LocalBlobStore(Path dir) throws IOException {
        this.root = dir.toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    @Override
    public void put(String name, InputStream content, long size, String contentType) throws IOException {
        Files.copy(content, resolve(name), StandardCopyOption.REPLACE_EXISTING);
    }

    @Override
    public Optional<Resource> get(String name) {
        Path p = resolve(name);
        return Files.isRegularFile(p) ? Optional.of(new PathResource(p)) : Optional.empty();
    }

    private Path resolve(String name) {
        Path p = root.resolve(name).normalize();
        if (!p.startsWith(root)) {
            throw new IllegalArgumentException("Invalid file name");
        }
        return p;
    }
}
