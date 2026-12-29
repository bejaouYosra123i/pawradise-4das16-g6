package com.pawradise.lostandfoundservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Uploads", description = "Téléversement et consultation des photos de signalements")
public class UploadController {
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final Map<String, String> TYPES = Map.of("image/jpeg", ".jpg", "image/png", ".png", "image/webp", ".webp");
    private static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private final Path folder;
    public UploadController(@Value("${lost-found.upload-dir:uploads/lost-found}") String uploadDir) {
        this.folder = Paths.get(uploadDir).toAbsolutePath().normalize();
    }
    @Operation(summary = "Téléverser une photo (JPEG, PNG ou WebP, 5 Mo max)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Photo enregistrée, retourne l'URL publique"),
            @ApiResponse(responseCode = "400", description = "Type ou taille de fichier invalide"),
            @ApiResponse(responseCode = "401", description = "Jeton Bearer absent ou invalide"),
            @ApiResponse(responseCode = "403", description = "Rôle USER ou ADMIN requis")
    })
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
    @Operation(summary = "Récupérer une photo téléversée (accès public, sans jeton)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Image retournée avec en-tête Cache-Control"),
            @ApiResponse(responseCode = "400", description = "Extension non autorisée ou nom de fichier invalide"),
            @ApiResponse(responseCode = "404", description = "Fichier introuvable")
    })
    @GetMapping("/{filename:.+}")
    public ResponseEntity<Resource> get(@PathVariable String filename) throws IOException {
        int dot = filename.lastIndexOf('.');
        String extension = dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!EXTENSIONS.contains(extension)) throw new IllegalArgumentException("Only JPEG, PNG and WebP images are allowed");
        if (filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
            throw new IllegalArgumentException("Invalid filename");
        }
        Path path = folder.resolve(filename).normalize();
        if (!path.startsWith(folder) || !folder.equals(path.getParent()) || !Files.isRegularFile(path)) {
            return ResponseEntity.notFound().build();
        }
        String type = extension.equals("png") ? "image/png" : extension.equals("webp") ? "image/webp" : "image/jpeg";
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(type)).cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic()).body(new UrlResource(path.toUri()));
    }
}
