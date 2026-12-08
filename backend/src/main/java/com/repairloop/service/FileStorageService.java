package com.repairloop.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.repairloop.common.ApiException;
import com.repairloop.config.AppProperties;

/** Validates uploaded device images and stores them on disk under random names. */
@Service
public class FileStorageService {

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg", "image/png", ".png", "image/webp", ".webp");

    private final Path root;
    private final AppProperties.Upload cfg;

    /** A stored file and its media type. */
    public record StoredFile(Resource resource, MediaType mediaType) {
    }

    public FileStorageService(AppProperties props) throws IOException {
        this.cfg = props.upload();
        this.root = Path.of(cfg.dir()).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public String storeImage(MultipartFile file) {
        String type = file.getContentType();
        if (file.isEmpty() || type == null || !cfg.allowedTypes().contains(type) || !EXTENSIONS.containsKey(type)) {
            throw ApiException.badRequest("Only JPEG, PNG or WebP images are allowed");
        }
        if (file.getSize() > cfg.maxBytes()) {
            throw ApiException.badRequest("Each image must be at most " + cfg.maxBytes() / (1024 * 1024) + " MB");
        }
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(12);
            if (!looksLikeImage(head)) {
                throw ApiException.badRequest("The file content is not a valid image");
            }
        } catch (IOException e) {
            throw ApiException.badRequest("Could not read the uploaded file");
        }
        String name = UUID.randomUUID() + EXTENSIONS.get(type);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, root.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Could not store file", e);
        }
        return name;
    }

    public StoredFile load(String name) {
        if (!name.matches("[0-9a-f\\-]{36}\\.(jpg|png|webp)")) {
            throw ApiException.notFound("File", name);
        }
        Path p = root.resolve(name).normalize();
        if (!p.startsWith(root) || !Files.isRegularFile(p)) {
            throw ApiException.notFound("File", name);
        }
        Resource r = new PathResource(p);
        MediaType type = switch (name.substring(name.lastIndexOf('.') + 1)) {
            case "png" -> MediaType.IMAGE_PNG;
            case "webp" -> MediaType.parseMediaType("image/webp");
            default -> MediaType.IMAGE_JPEG;
        };
        return new StoredFile(r, type);
    }

    /** Checks magic numbers for JPEG, PNG and WebP. */
    static boolean looksLikeImage(byte[] h) {
        if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return true;
        }
        if (h.length >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G') {
            return true;
        }
        return h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
    }
}
