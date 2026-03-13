package com.pankaj.dpiengine.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pankaj.dpiengine.config.StorageProperties;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileStorageService {

    private final StorageProperties storageProperties;
    private final ObjectMapper objectMapper;

    public FileStorageService(StorageProperties storageProperties, ObjectMapper objectMapper) {
        this.storageProperties = storageProperties;
        this.objectMapper = objectMapper;
    }

    public Path rootDirectory() {
        return storageProperties.getRoot().toAbsolutePath().normalize();
    }

    public void resetStorage() {
        Path root = rootDirectory();
        try {
            if (Files.exists(root)) {
                try (var paths = Files.walk(root)) {
                    paths.sorted(Comparator.reverseOrder())
                            .forEach(path -> {
                                try {
                                    Files.deleteIfExists(path);
                                } catch (IOException exception) {
                                    throw new IllegalStateException("Unable to delete " + path, exception);
                                }
                            });
                }
            }
            Files.createDirectories(root);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to initialize storage root " + root, exception);
        }
    }

    public Path createJobDirectory(UUID jobId) {
        Path directory = rootDirectory().resolve(jobId.toString());
        try {
            Files.createDirectories(directory);
            return directory;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to create job directory " + directory, exception);
        }
    }

    public void storeInputFile(MultipartFile file, Path target) {
        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, target);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to store uploaded PCAP", exception);
        }
    }

    public void writeJson(Path target, Object value) {
        try {
            Files.createDirectories(target.getParent());
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(target.toFile(), value);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to write JSON report " + target, exception);
        }
    }
}
