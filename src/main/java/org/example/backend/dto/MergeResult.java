package org.example.backend.dto;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MergeResult {
    private boolean success;
    private Long fileId;
    private String filePath;
    private String fileName;
    private Long fileSize;
    private String md5;
    private String message;
    private Integer uploadedChunks;
    private Integer totalChunks;

    public static MergeResult success(Long fileId, String filePath, String fileName,
                                      Long fileSize, String md5, Integer uploadedChunks,
                                      Integer totalChunks) {
        return new MergeResult(true, fileId, filePath, fileName, fileSize, md5,
                "文件合并成功", uploadedChunks, totalChunks);
    }

    public static MergeResult fail(String message) {
        return new MergeResult(false, null, null, null, null, null,
                message, 0, 0);
    }
}