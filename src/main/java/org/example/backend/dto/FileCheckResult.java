package org.example.backend.dto;

import lombok.Data;

import java.util.List;



@Data
public class FileCheckResult {
    private boolean exist;
    private boolean skipUpload;
    private Long fileId;
    private List<Integer> uploadedChunks;
    private Integer totalChunks;
    private Long chunkSize;
    private String filePath;
    private Integer uploadStatus;
}