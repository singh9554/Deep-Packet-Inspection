package com.pankaj.dpiengine.storage;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class StartupCleanup implements ApplicationRunner {

    private final FileStorageService fileStorageService;

    public StartupCleanup(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @Override
    public void run(ApplicationArguments args) {
        fileStorageService.resetStorage();
    }
}
