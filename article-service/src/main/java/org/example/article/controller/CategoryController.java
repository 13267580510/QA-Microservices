package org.example.article.controller;

import org.example.article.model.Category;
import org.example.article.service.CategoryService;
import org.example.common.Res.ApiResponse;
import org.example.common.Res.ResponseStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/article/categories")
public class CategoryController {
    
    @Autowired
    private CategoryService categoryService;
    
    @PostMapping
    public ResponseEntity<ApiResponse> createCategory(@RequestBody Category category) {
        Category createdCategory = categoryService.createCategory(category);
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                createdCategory
                )
            );
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getCategory(@PathVariable Long id) {
        Category category = categoryService.getCategoryById(id);
        if (category == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                category
                )
            );
    }
//
//    @GetMapping
//    public ResponseEntity<ApiResponse> getCategories(
//            @RequestParam(required = false) Long parentId,
//            @RequestParam(required = false) Integer level) {
//        List<Category> categories;
//        if (parentId != null) {
//            categories = categoryService.getCategoriesByParentId(parentId);
//        } else if (level != null) {
//            categories = categoryService.getCategoriesByLevel(level);
//        } else {
//            categories = categoryService.getAllCategories();
//        }
//        return ResponseEntity.ok(
//            ApiResponse.success(
//                ResponseStatus.SUCCESS.getCode(),
//                ResponseStatus.SUCCESS.getMessage(),
//                categories
//                )
//            );
//    }
    
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse> updateCategory(@PathVariable Long id, @RequestBody CategoryUpdateRequest request) {
        Category updatedCategory = categoryService.updateCategory(
                id, request.getName(), request.getDescription(), request.getParentId(), request.getLevel());
        if (updatedCategory == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                updatedCategory
                )
            );
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteCategory(@PathVariable Long id) {
        categoryService.deleteCategory(id);
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                null
                )
            );
    }
    
    // 请求体类
    static class CategoryUpdateRequest {
        private String name;
        private String description;
        private Long parentId;
        private Integer level;
        
        // getters and setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public Long getParentId() { return parentId; }
        public void setParentId(Long parentId) { this.parentId = parentId; }
        public Integer getLevel() { return level; }
        public void setLevel(Integer level) { this.level = level; }
    }
}
