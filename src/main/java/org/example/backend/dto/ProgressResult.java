package org.example.backend.dto;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

@Data
public class ProgressResult {
    private Long fileId;
    private String fileName;
    private Integer uploadedChunks;
    private Integer totalChunks;
    private Double progress;
    private Integer uploadStatus;
    private String statusDesc;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastUploadTime;

    private Long uploadedSize;
    private Long totalSize;

    public void calculateProgress() {
        if (totalChunks != null && totalChunks > 0) {
            this.progress = (uploadedChunks.doubleValue() / totalChunks) * 100.0;
        } else {
            this.progress = 0.0;
        }
    }

    public String getStatusDesc() {
        if (uploadStatus == null) return "未知";
        switch (uploadStatus) {
            case 0: return "等待上传";
            case 1: return "上传中";
            case 2: return "已完成";
            case 3: return "上传失败";
            default: return "未知状态";
        }
    }
}