package org.example.file.model;

import lombok.Data;
import java.util.List;

/**
 * 文件校验结果 DTO
 * 用途：文件上传前校验返回的结果（判断是否已上传、断点续传等）
 */
@Data
public class FileCheckResult {
    /**
     * 文件是否已存在（数据库/存储系统中）
     */
    private boolean exist;
    
    /**
     * 是否跳过上传（文件已完整上传，无需再传）
     */
    private boolean skipUpload;
    
    /**
     * 文件唯一ID（新建/已存在的文件ID）
     */
    private Long fileId;
    
    /**
     * 已上传的切片索引列表（断点续传用）
     */
    private List<Integer> uploadedChunks;
    
    /**
     * 文件总分片数
     */
    private Integer totalChunks;
    
    /**
     * 单切片大小（字节，默认10MB）
     */
    private Long chunkSize;
    
    /**
     * 文件最终存储路径（仅文件完整上传后返回）
     */
    private String filePath;
    
    /**
     * 上传状态：0-未开始 1-上传中 2-已完成 3-失败
     */
    private Integer uploadStatus;
    
    /**
     * 提示消息（如校验失败原因、断点续传提示等）
     */
    private String message;
    
    /**
     * 上传状态枚举
     */
    public static class UploadStatus {
        public static final int NOT_STARTED = 0;
        public static final int UPLOADING = 1;
        public static final int COMPLETED = 2;
        public static final int DEFEAT = 3;
    }
    
    /**
     * 创建默认的 FileCheckResult 对象
     */
    public static FileCheckResult createDefault() {
        FileCheckResult result = new FileCheckResult();
        result.setExist(false);
        result.setSkipUpload(false);
        result.setUploadedChunks(java.util.Collections.emptyList());
        result.setUploadStatus(UploadStatus.NOT_STARTED);
        result.setMessage("");
        return result;
    }
}