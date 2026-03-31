package org.example.backend.repository;

import org.example.backend.model.Article;
import org.example.backend.model.ArticleCollect;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ArticleCollectRepository extends JpaRepository<ArticleCollect, Long> {
    boolean existsByUserIdAndArticleId(Long userId, Long articleId);

    void deleteByUserIdAndArticleId(Long userId, Long articleId);

    long countByUserId(Long userId);

    @Query("SELECT a FROM Article a JOIN ArticleCollect ac ON a.id = ac.articleId WHERE ac.userId = :userId AND a.status != 'DELETED'")
    Page<Article> findCollectedArticlesByUserId(@Param("userId") Long userId, Pageable pageable);

    Optional<ArticleCollect> findByUserIdAndArticleId(Long userId, Long articleId);
}