package org.example.backend.repository;

import org.example.backend.model.Article;
import org.example.backend.model.ArticleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface ArticleRepository extends JpaRepository<Article, Long> {
    // 根据作者ID查询文章
    Page<Article> findByUserId(Long userId, Pageable pageable);

    // 根据作者ID和状态查询文章
    Page<Article> findByUserIdAndStatus(Long userId, Article.ArticleStatus status, Pageable pageable);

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
            @Param("status") Article.ArticleStatus status,
            @Param("keyword") String keyword,
            Pageable pageable);

    // 查询未删除的文章（分页）
    @Query("SELECT a FROM Article a WHERE a.status != 'DELETED'")
    Page<Article> findAllNotDeleted(Pageable pageable);

    /**
     * 多条件分页查询文章（与 AdminArticleService 中的调用参数对应）
     * 适配你的查询需求：状态、是否被举报、作者ID、标题模糊查询、摘要模糊查询、时间范围
     */
    /**
     * 多条件分页查询文章（移除 isReported 筛选，保留其他核心查询条件）
     * 适配需求：状态、作者ID、标题模糊查询、摘要模糊查询、时间范围
     */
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

    // 统计用户文章数量
    Integer countByUserId(Long userId);
}