package com.revente.backend.infrastructure.external;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class LocalFileStorageServiceTest {

    @Test
    void crafted_filename_staysInsideUploadFolder() throws Exception {
        LocalFileStorageService storage = new LocalFileStorageService();
        MockMultipartFile file = new MockMultipartFile("file", "../../etc/evil name.pdf", "application/pdf",
                new byte[] { 1 });

        Path stored = Paths.get(storage.store(file, "tickets"));

        Path root = Paths.get("uploads", "tickets").toAbsolutePath().normalize();
        assertThat(stored.normalize().getParent()).isEqualTo(root);
        assertThat(stored.getFileName().toString()).endsWith("_evil_name.pdf");
        Files.deleteIfExists(stored);
    }
}
