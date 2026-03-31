package org.example.backend.dto;

import lombok.Data;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.constraints.NotNull;

@Data
public class ChunkUploadRequest {
    @NotNull(message = "文件ID不能为空")
    private Long fileId;

    @NotNull(message = "切片索引不能为空")
    private Integer chunkIndex;

    private String chunkHash;

    private Integer totalChunks;

    private String clientIp;
}