package org.example.backend.dto;

import lombok.Data;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Data
public class BatchStatusUpdateRequest {
    @NotEmpty(message = "文件ID列表不能为空")
    private List<Long> fileIds;

    @NotNull(message = "目标状态不能为空")
    private Integer targetStatus;

    private String remark;
}