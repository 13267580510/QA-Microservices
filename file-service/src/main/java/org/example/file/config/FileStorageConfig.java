package org.example.file.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Paths;


import java.io.IOException;
import java.nio.file.Path;
@Component
@ConfigurationProperties(prefix = "file.storage")
@Data
@Slf4j
public class FileStorageConfig {

    private String path = "./file-service/file";
    private boolean autoCreateDir = true;

    @PostConstruct
    public void init() {
        if (autoCreateDir) {
            try {
                Path storagePath = getRootPath();
                if (!Files.exists(storagePath)) {
                    Files.createDirectories(storagePath);
                    log.info("创建文件存储目录: {}");
                }
                log.info("文件存储目录: {}");
            } catch (IOException e) {
                log.info("创建文件存储目录失败");
            }
        }
    }

    public Path getRootPath() {
        return Paths.get(path).toAbsolutePath();
    }
}