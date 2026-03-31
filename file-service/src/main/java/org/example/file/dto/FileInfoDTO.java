package org.example.file.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FileInfoDTO {
    private Long id;
    private String fileName;
    private String filePath;
    private String category;
    private Long fileSize;
    private Long userId;
    private LocalDateTime createTime;
}