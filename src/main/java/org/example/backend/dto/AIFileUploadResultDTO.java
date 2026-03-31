package org.example.backend.dto;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class AIFileUploadResultDTO {
    private String sessionId;
    private String fileName;
    private String fileType;
    private long fileSize;
    private String extractedText;
    private String summary; // 可选的摘要
    private List<String> keyPoints; // 关键点
    private boolean success;
    private String errorMessage;
    private LocalDateTime uploadTime;
}
