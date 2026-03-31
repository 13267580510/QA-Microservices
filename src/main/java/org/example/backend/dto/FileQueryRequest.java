package org.example.backend.dto;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

@Data
public class FileQueryRequest {
    private Long userId;
    private String category;
    private String fileName;
    private Integer uploadStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    private Integer page = 1;
    private Integer size = 20;
    private String orderBy = "createTime";
    private String order = "desc";
}