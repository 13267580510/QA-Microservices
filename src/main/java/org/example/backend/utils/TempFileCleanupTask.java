package org.example.backend.utils;

import org.springframework.beans.factory.annotation.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;

@Component
@Slf4j
public class TempFileCleanupTask {

    @Value("${upload.temp.dir:/temp/uploads}")
    private String tempDir;

    @Value("${upload.temp.expire.hours:24}")
    private int expireHours;

    @Scheduled(cron = "0 0 2 * * ?") // 每天凌晨2点执行
    public void cleanupExpiredTempFiles() {
        try {
            Path tempPath = Paths.get(tempDir);
            if (!Files.exists(tempPath)) {
                return;
            }

            Files.walk(tempPath)
                    .filter(Files::isRegularFile)
                    .filter(this::isExpired)
                    .forEach(this::deleteFile);

        } catch (IOException e) {
            log.error("清理临时文件失败", e);
        }
    }

    private boolean isExpired(Path filePath) {
        try {
            FileTime lastModifiedTime = Files.getLastModifiedTime(filePath);
            long hoursSinceModified = Duration.between(
                    lastModifiedTime.toInstant(),
                    Instant.now()
            ).toHours();

            return hoursSinceModified > expireHours;

        } catch (IOException e) {
            return false;
        }
    }

    private void deleteFile(Path filePath) {
        try {
            Files.delete(filePath);
            log.info("删除过期临时文件: {}", filePath);
        } catch (IOException e) {
            log.warn("删除文件失败: {}", filePath, e);
        }
    }
}