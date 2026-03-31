package org.example.article.repository;

import org.example.article.model.Article;
import org.example.article.model.ArticleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface ArticleRepository extends JpaRepository<Article, Long>, JpaSpecificationExecutor<Article> {
    Page<Article> findByTitleContainingOrContentContaining(String title, String content, Pageable pageable);
    Page<Article> findByUserId(Long userId, Pageable pageable);
    Page<Article> findByCategoryId(Long categoryId, Pageable pageable);
    Page<Article> findByStatus(ArticleStatus status, Pageable pageable);
    
    @Query("SELECT a FROM Article a WHERE a.status = :status ORDER BY a.viewCount DESC")
    Page<Article> findMostViewed(ArticleStatus status, Pageable pageable);
    
    @Query("SELECT a FROM Article a WHERE a.status = :status ORDER BY a.likeCount DESC")
    Page<Article> findMostLiked(ArticleStatus status, Pageable pageable);
    
    @Query("SELECT a FROM Article a WHERE a.status = :status ORDER BY a.createdAt DESC")
    Page<Article> findLatest(ArticleStatus status, Pageable pageable);


    @Query("SELECT a FROM Article a " +
            "WHERE (:status IS NULL OR a.status = :status) " +
            "AND (:authorId IS NULL OR a.userId = :authorId) " +
            "AND (:title IS NULL OR a.title LIKE :title) " +
            "AND (:summary IS NULL OR a.summary LIKE :summary) " +
            "AND (:startTime IS NULL OR a.createdAt >= :startTime) " +
            "AND (:endTime IS NULL OR a.createdAt <= :endTime) " +
            "ORDER BY a.createdAt DESC")
    Page<Article> findArticles(
            // 移除 isReported 参数，保留其他查询参数（顺序对应，逻辑一致）
            @Param("status") ArticleStatus status,
            @Param("authorId") Long authorId,
            @Param("title") String title,
            @Param("summary") String summary,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            // 分页参数
            Pageable pageable
    );





    // 根据作者ID和状态查询文章
    Page<Article> findByUserIdAndStatus(Long userId, ArticleStatus status, Pageable pageable);

    // 模糊搜索文章
    @Query("SELECT a FROM Article a " +
            "WHERE a.status != 'DELETED' " +
            "AND (LOWER(a.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(a.summary) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(a.content) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Article> searchArticles(@Param("keyword") String keyword, Pageable pageable);

    // 根据作者ID和关键词搜索
    @Query("SELECT a FROM Article a " +
            "WHERE a.userId = :userId " +
            "AND a.status != 'DELETED' " +
            "AND (LOWER(a.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(a.summary) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Article> findByUserIdAndKeyword(@Param("userId") Long userId, @Param("keyword") String keyword, Pageable pageable);

    // 根据作者ID、状态和关键词搜索
    @Query("SELECT a FROM Article a " +
            "WHERE a.userId = :userId " +
            "AND a.status = :status " +
            "AND (LOWER(a.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(a.summary) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<Article> findByUserIdAndStatusAndKeyword(
            @Param("userId") Long userId,
            @Param("status") ArticleStatus status,
            @Param("keyword") String keyword,
            Pageable pageable);

    // 查询未删除的文章（分页）
    @Query("SELECT a FROM Article a WHERE a.status != 'DELETED'")
    Page<Article> findAllNotDeleted(Pageable pageable);


    // 统计用户文章数量
    Integer countByUserId(Long userId);
}
