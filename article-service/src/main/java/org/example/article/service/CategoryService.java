package org.example.article.service;

import org.example.article.model.Category;
import org.example.article.repository.CategoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class CategoryService {
    
    @Autowired
    private CategoryRepository categoryRepository;
    
    public Category createCategory(Category category) {
        return categoryRepository.save(category);
    }
    
    public Category getCategoryById(Long id) {
        return categoryRepository.findById(id).orElse(null);
    }
    
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }
    
    public List<Category> getCategoriesByParentId(Long parentId) {
        return categoryRepository.findByParentId(parentId);
    }
    
    public List<Category> getCategoriesByLevel(Integer level) {
        return categoryRepository.findByLevel(level);
    }
    
    public Category updateCategory(Long id, String name, String description, Long parentId, Integer level) {
        Category category = categoryRepository.findById(id).orElse(null);
        if (category != null) {
            category.setName(name);
            category.setDescription(description);
            category.setParentId(parentId);
            category.setLevel(level);
            categoryRepository.save(category);
        }
        return category;
    }
    
    public void deleteCategory(Long id) {
        categoryRepository.deleteById(id);
    }
}
