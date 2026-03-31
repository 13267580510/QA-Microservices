package org.example.backend.repository;

import org.example.backend.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {
    // 查询所有分类（按id升序，便于树形构建）
    List<Category> findAllByOrderByIdAsc();

    // 可选：根据父分类id查询子分类
    List<Category> findByParentIdOrderByIdAsc(Long parentId);
}