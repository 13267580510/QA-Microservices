package org.example.backend.dto;


import lombok.Data;
import jakarta.validation.constraints.NotNull;

@Data
public class MergeRequest {
    @NotNull(message = "文件ID不能为空")
    private Long fileId;

    private Boolean deleteChunks = true;
}