package com.pawradise.lostandfoundservice.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/uploads")
public class UploadController {
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final Map<String, String> TYPES = Map.of("image/jpeg", ".jpg", "image/png", ".png", "image/webp", ".webp");
    private final Path folder;
    public UploadController(@Value("${lost-found.upload-dir:uploads/lost-found}") String uploadDir) {
        this.folder = Paths.get(uploadDir).toAbsolutePath().normalize();
    }
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> upload(@RequestPart("file") MultipartFile file) throws IOException {
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!TYPES.containsKey(type)) throw new IllegalArgumentException("Only JPEG, PNG and WebP images are allowed");
        if (file.isEmpty() || file.getSize() > MAX_SIZE) throw new IllegalArgumentException("Image must be between 1 byte and 5 MB");
        Files.createDirectories(folder);
        String filename = UUID.randomUUID().toString().replace("-", "") + TYPES.get(type);
        file.transferTo(folder.resolve(filename));
        return Map.of("url", "/lost-found/api/uploads/" + filename);
    }
    @GetMapping("/{filename:[a-fA-F0-9]{32}\\.(jpg|png|webp)}")
    public ResponseEntity<Resource> get(@PathVariable String filename) throws IOException {
        Path path = folder.resolve(filename).normalize();
        if (!path.startsWith(folder) || !Files.isRegularFile(path)) return ResponseEntity.notFound().build();
        String type = filename.endsWith(".png") ? "image/png" : filename.endsWith(".webp") ? "image/webp" : "image/jpeg";
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(type)).cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic()).body(new UrlResource(path.toUri()));
    }
}
