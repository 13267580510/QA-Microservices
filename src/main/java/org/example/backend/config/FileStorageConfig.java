package org.example.backend.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.example.backend.service.ai.document.DocumentReaderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
@Component
@ConfigurationProperties(prefix = "file.storage")
@Data
public class FileStorageConfig {
    private static final Logger log = LoggerFactory.getLogger(DocumentReaderService.class);

    private String path = "./storage/files";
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