package com.pankaj.dpiengine.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "dpi.storage")
public class StorageProperties {

    private Path root = Path.of("./data/jobs");

    public Path getRoot() {
        return root;
    }

    public void setRoot(Path root) {
        this.root = root;
    }
}
