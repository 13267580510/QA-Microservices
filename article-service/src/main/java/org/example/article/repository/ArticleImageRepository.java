package org.example.article.repository;

import org.example.article.model.ArticleImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ArticleImageRepository extends JpaRepository<ArticleImage, Long> {
    List<ArticleImage> findByArticleId(Long articleId);

    @Query("SELECT ai.imageUrl FROM ArticleImage ai WHERE ai.articleId = :articleId")
    List<String> findImageUrlsByArticleId(@Param("articleId") Long articleId);

    void deleteByArticleId(Long articleId);
}