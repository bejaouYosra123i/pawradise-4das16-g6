package com.pawradise.lostandfoundservice.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.transaction.annotation.Transactional
class UploadControllerTest {

    @TempDir
    static Path uploadDir;

    @DynamicPropertySource
    static void uploadDirectory(DynamicPropertyRegistry registry) {
        registry.add("lost-found.upload-dir", () -> uploadDir.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UploadController controller;

    @Autowired
    private com.pawradise.lostandfoundservice.repository.ReportRepository reports;

    private void publish(String filename) {
        var report = new com.pawradise.lostandfoundservice.entity.FoundReport();
        report.setAnimalType("Dog");
        report.setPhotoUrl("/api/lost-found/api/uploads/" + filename);
        reports.saveAndFlush(report);
    }

    @BeforeEach
    void cleanUploadDir() throws Exception {
        try (var files = Files.list(uploadDir)) {
            for (Path path : files.toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    @Test
    void multipartUploadRequiresUserRole() throws Exception {
        var file = new org.springframework.mock.web.MockMultipartFile("file", "pet.png", "image/png", new byte[]{1, 2});
        var upload = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/uploads");
        mockMvc.perform(upload.file(file)).andExpect(status().isUnauthorized());
        mockMvc.perform(upload.with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .jwt().authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.url").isString());
    }

    @Test
    void validImageReturns200WithContentTypeAndCacheControl() throws Exception {
        byte[] bytes = new byte[] {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};
        Files.write(uploadDir.resolve("0123456789abcdef0123456789abcdef.png"), bytes);
        publish("0123456789abcdef0123456789abcdef.png");

        mockMvc.perform(get("/api/uploads/0123456789abcdef0123456789abcdef.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL,
                        org.hamcrest.Matchers.containsString("max-age=604800")))
                .andExpect(content().bytes(bytes));
    }

    @Test
    void jpegAndWebpExtensionsMapToTheirContentTypes() throws Exception {
        Files.write(uploadDir.resolve("0123456789abcdef0123456789abcdef.jpeg"), new byte[] {1});
        Files.write(uploadDir.resolve("0123456789abcdef0123456789abcdef.webp"), new byte[] {2});
        publish("0123456789abcdef0123456789abcdef.jpeg");
        publish("0123456789abcdef0123456789abcdef.webp");

        mockMvc.perform(get("/api/uploads/0123456789abcdef0123456789abcdef.jpeg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"));
        mockMvc.perform(get("/api/uploads/0123456789abcdef0123456789abcdef.webp"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/webp"));
    }

    @Test
    void unpublishedPhotoIsNotPublic() throws Exception {
        Files.write(uploadDir.resolve("unpublished.png"), new byte[] {1});
        mockMvc.perform(get("/api/uploads/unpublished.png")).andExpect(status().isNotFound());
    }

    @Test
    void unknownExtensionIsRejected() throws Exception {
        Files.write(uploadDir.resolve("secret.txt"), "secret".getBytes());

        mockMvc.perform(get("/api/uploads/secret.txt"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pathTraversalIsRejected() throws Exception {
        Path outside = uploadDir.getParent().resolve("outside-secret.jpg");
        Files.write(outside, "secret".getBytes());
        try {
            // Encoded traversal reaching the controller
            int status = mockMvc.perform(get("/api/uploads/..%2Foutside-secret.jpg"))
                    .andReturn().getResponse().getStatus();
            org.assertj.core.api.Assertions.assertThat(status).isIn(400, 404);

            // Literal "../" in the path variable reaches the controller's validation
            assertThatThrownBy(() -> controller.get("../outside-secret.jpg"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Invalid filename");
        } finally {
            Files.deleteIfExists(outside);
        }
    }
}
