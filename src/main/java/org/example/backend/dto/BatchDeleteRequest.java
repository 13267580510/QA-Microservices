package org.example.backend.dto;

import lombok.Data;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

@Data
public class BatchDeleteRequest {
    @NotEmpty(message = "文件ID列表不能为空")
    private List<Long> fileIds;

    private Boolean deletePhysicalFile = false;
}