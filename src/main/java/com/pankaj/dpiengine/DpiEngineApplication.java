package com.pankaj.dpiengine;

import com.pankaj.dpiengine.config.EngineProperties;
import com.pankaj.dpiengine.config.StorageProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({StorageProperties.class, EngineProperties.class})
public class DpiEngineApplication {

    public static void main(String[] args) {
        SpringApplication.run(DpiEngineApplication.class, args);
    }
}
