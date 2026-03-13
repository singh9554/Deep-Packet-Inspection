package com.pankaj.dpiengine.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pankaj.dpiengine.config.StorageProperties;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void resetStorageRemovesLeftoverFiles() throws Exception {
        StorageProperties properties = new StorageProperties();
        properties.setRoot(tempDir);
        Files.createDirectories(tempDir.resolve("old-job"));
        Files.writeString(tempDir.resolve("old-job/report.json"), "{}");

        FileStorageService storageService = new FileStorageService(properties, new ObjectMapper());
        storageService.resetStorage();

        assertThat(Files.exists(tempDir.resolve("old-job"))).isFalse();
        assertThat(Files.exists(tempDir)).isTrue();
    }
}
