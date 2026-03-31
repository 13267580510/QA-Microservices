package org.example.article.repository;

import org.example.article.model.Article;
import org.example.article.model.ArticleCollect;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import org.springframework.data.repository.query.Param;


public interface ArticleCollectRepository extends JpaRepository<ArticleCollect, Long> {
    Optional<ArticleCollect> findByArticleIdAndUserId(Long articleId, Long userId);
    Page<ArticleCollect> findByUserId(Long userId, Pageable pageable);
    void deleteAllByArticleId(Long articleId);
    boolean existsByUserIdAndArticleId(Long userId, Long articleId);



}
