package org.example.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 分页请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageRequest implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 当前页码（从 1 开始）
     */
    private Integer pageNum = 1;
    
    /**
     * 每页数量
     */
    private Integer pageSize = 10;
    
    /**
     * 排序字段
     */
    private String sortBy;
    
    /**
     * 排序方向：asc, desc
     */
    private String sortOrder = "desc";
    
    /**
     * 获取偏移量（用于数据库查询）
     */
    public Integer getOffset() {
        return (pageNum - 1) * pageSize;
    }
    
    /**
     * 构建分页请求
     */
    public static PageRequest of(Integer pageNum, Integer pageSize) {
        return new PageRequest(pageNum, pageSize, null, "desc");
    }
    
    /**
     * 构建分页请求（带排序）
     */
    public static PageRequest of(Integer pageNum, Integer pageSize, String sortBy, String sortOrder) {
        return new PageRequest(pageNum, pageSize, sortBy, sortOrder);
    }
}