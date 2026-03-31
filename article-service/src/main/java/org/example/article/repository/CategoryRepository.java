package org.example.article.repository;

import org.example.article.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByParentId(Long parentId);
    List<Category> findByLevel(Integer level);
      // 查询所有分类（按id升序，便于树形构建）
    List<Category> findAllByOrderByIdAsc();

    // 可选：根据父分类id查询子分类
    List<Category> findByParentIdOrderByIdAsc(Long parentId);
}
