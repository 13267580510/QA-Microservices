package org.example.article.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.example.article.model.Category;

import java.util.List;

/**
 * 树形分类数据传输对象
 * 用于返回无限级分类结构（如分类导航、树形选择器）
 */
@Data
public class CategoryTreeDTO  {

    /**
     * 分类ID
     */
    private Long id;

    /**
     * 分类名称
     */
    private String name;

    /**
     * 父分类ID
     */
    private Long parentId;

    /**
     * 子分类列表（递归树形结构）
     */
    private List<CategoryTreeDTO> children;


    /**
     * 从 Category 实体转换为树形 DTO
     */
    public static CategoryTreeDTO fromCategory(Category category) {
        CategoryTreeDTO dto = new CategoryTreeDTO();
        dto.setId(category.getId());
        dto.setName(category.getName());
        dto.setParentId(category.getParentId());
        return dto;
    }
}