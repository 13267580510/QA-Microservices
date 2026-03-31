package org.example.backend.repository;

import org.example.backend.model.ArticleReport;
import org.example.backend.model.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文章举报仓库接口（操作article_reports表，适配Article仅含userId）
 */
@Repository
public interface ArticleReportRepository extends JpaRepository<ArticleReport, Long> {
    /**
     * 校验：是否存在指定 文章ID、举报人ID、指定状态 的举报记录
     */
    boolean existsByArticleIdAndReporterIdAndStatus(Long articleId, Long reporterId, ReportStatus status);

    /**
     * 校验：是否存在指定 文章ID、举报人ID、且状态在指定集合中的举报记录（重复举报核心校验）
     */
    boolean existsByArticleIdAndReporterIdAndStatusIn(Long articleId, Long reporterId, List<ReportStatus> statuses);

    // 多条件分页查询文章举报（与AdminArticleService中的查询逻辑对应，适配Article实体）
    // 沿用QuestionReportRepository的查询风格，支持状态、时间范围、文章ID、举报人ID筛选
    @Query("SELECT ar FROM ArticleReport ar " +
            "WHERE (:status IS NULL OR ar.status = :status) " +
            "AND (:startTime IS NULL OR ar.reportTime >= :startTime) " +
            "AND (:endTime IS NULL OR ar.reportTime <= :endTime) " +
            "AND (:articleId IS NULL OR ar.article.id = :articleId) " +
            "AND (:reporterId IS NULL OR ar.reporter.id = :reporterId) " +
            "ORDER BY ar.reportTime DESC")
    Page<ArticleReport> findArticleReports(
            @Param("status") ReportStatus status,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("articleId") Long articleId,
            @Param("reporterId") Long reporterId,
            Pageable pageable
    );
}