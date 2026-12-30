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

import com.pawradise.lostandfoundservice.repository.ReportRepository;
import com.pawradise.lostandfoundservice.repository.EvidenceRepository;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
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
    private final ReportRepository reports;
    private final EvidenceRepository evidences;
    public UploadController(@Value("${lost-found.upload-dir:uploads/lost-found}") String uploadDir, ReportRepository reports, EvidenceRepository evidences) {
        this.evidences = evidences;
        this.reports = reports;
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
    public Map<String, String> upload(@RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean privateEvidence) throws IOException {
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!TYPES.containsKey(type)) throw new IllegalArgumentException("Only JPEG, PNG and WebP images are allowed");
        if (file.isEmpty() || file.getSize() > MAX_SIZE) throw new IllegalArgumentException("Image must be between 1 byte and 5 MB");
        String filename = UUID.randomUUID().toString().replace("-", "") + TYPES.get(type);
        if (privateEvidence) {
            String owner = currentOwner();
            Path directory = folder.resolve("private").resolve(owner);
            Files.createDirectories(directory);
            file.transferTo(directory.resolve(filename));
            return Map.of("url", "/lost-found/api/uploads/private/" + owner + "/" + filename);
        }
        Files.createDirectories(folder);
        file.transferTo(folder.resolve(filename));
        return Map.of("url", "/lost-found/api/uploads/" + filename);
    }
    private static String currentOwner() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwt) || !auth.isAuthenticated()
                || jwt.getToken().getSubject() == null || jwt.getToken().getSubject().isBlank()) {
            throw new AccessDeniedException("Authenticated subject required");
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(jwt.getToken().getSubject().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @GetMapping("/private/{owner}/{filename}")
    public ResponseEntity<Resource> privatePhoto(@PathVariable String owner, @PathVariable String filename) throws IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        boolean staff = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (!owner.matches("[a-f0-9]{64}") || (!currentOwner().equals(owner) && !staff)) {
            throw new AccessDeniedException("Owner or staff required");
        }
        if (!filename.matches("[a-f0-9]{32}\\.(jpg|png|webp)")) return ResponseEntity.notFound().build();
        Path path = folder.resolve("private").resolve(owner).resolve(filename);
        if (!Files.isRegularFile(path)) return ResponseEntity.notFound().build();
        String type = filename.endsWith(".png") ? "image/png" : filename.endsWith(".webp") ? "image/webp" : "image/jpeg";
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(type))
                .cacheControl(CacheControl.noStore()).body(new UrlResource(path.toUri()));
    }

    @Operation(summary = "Récupérer une photo téléversée (accès public, sans jeton)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Image retournée avec en-tête Cache-Control"),
            @ApiResponse(responseCode = "400", description = "Extension non autorisée ou nom de fichier invalide"),
            @ApiResponse(responseCode = "404", description = "Fichier introuvable")
    })
    @GetMapping("/{filename:.+}")
    public ResponseEntity<Resource> get(@PathVariable String filename) throws IOException {
        validateFilename(filename);
        // Only published report photos may be read without authentication.
        String url = "/lost-found/api/uploads/" + filename;
        // Evidence takes precedence if the same file was also used as a report photo.
        boolean isEvidence = !evidences.findByFileUrlIn(List.of(url, "/api" + url)).isEmpty();
        if (isEvidence || (!reports.existsByPhotoUrl(url) && !reports.existsByPhotoUrl("/api" + url))) {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (!(auth instanceof JwtAuthenticationToken jwt) || !auth.isAuthenticated()) {
                return ResponseEntity.notFound().build();
            }
            String subject = jwt.getToken().getSubject();
            boolean staff = auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
            boolean allowed = staff || (subject != null && evidences.findByFileUrlIn(List.of(url, "/api" + url))
                    .stream().anyMatch(e -> (e.getClaim() != null && subject.equals(e.getClaim().getClaimantId()))
                            || (e.getSighting() != null && subject.equals(e.getSighting().getObserverId()))));
            if (!allowed) return ResponseEntity.notFound().build();
            return serveLegacyPhoto(filename, false);
        }
        return serveLegacyPhoto(filename, true);
    }

    private static String validateFilename(String filename) {
        int dot = filename.lastIndexOf('.');
        String extension = dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!EXTENSIONS.contains(extension)) throw new IllegalArgumentException("Only JPEG, PNG and WebP images are allowed");
        if (filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
            throw new IllegalArgumentException("Invalid filename");
        }
        return extension;
    }

    private ResponseEntity<Resource> serveLegacyPhoto(String filename, boolean publicPhoto) throws IOException {
        String extension = validateFilename(filename);
        Path path = folder.resolve(filename).normalize();
        if (!path.startsWith(folder) || !folder.equals(path.getParent()) || !Files.isRegularFile(path)) {
            return ResponseEntity.notFound().build();
        }
        String type = extension.equals("png") ? "image/png" : extension.equals("webp") ? "image/webp" : "image/jpeg";
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(type))
                .cacheControl(publicPhoto ? CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic() : CacheControl.noStore())
                .body(new UrlResource(path.toUri()));
    }
}
