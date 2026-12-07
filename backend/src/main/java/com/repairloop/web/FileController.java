package com.repairloop.web;

import java.time.Duration;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.repairloop.service.FileStorageService;

@RestController
public class FileController {

    private final FileStorageService files;

    public FileController(FileStorageService files) {
        this.files = files;
    }

    /** Images use unguessable random names, so they can be embedded in img tags. */
    @GetMapping("/api/files/{name}")
    public ResponseEntity<Resource> get(@PathVariable String name) {
        Resource r = files.load(name);
        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(r).orElseThrow())
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)))
                .header("X-Content-Type-Options", "nosniff")
                .body(r);
    }
}
