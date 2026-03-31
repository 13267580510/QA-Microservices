package org.example.article.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;


/**
 * 文章举报实体（对应article_reports表，适配Article仅含userId）
 */
@Entity
@Data
@Table(name = "article_reports")
public class ArticleReport {
    // 举报状态枚举（与需求一致）

    // 主键
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 关联被举报的文章（多对一：多个举报对应一篇文章，与Article实体适配）
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "article_id", nullable = false)
    private Article article;

    // 关联举报人（多对一：多个举报对应一个用户，用于后续查询举报人名称）
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_id", nullable = false)
    private User reporter;

    // 举报原因
    @Column(name = "reason", columnDefinition = "TEXT", nullable = false)
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String description;

    // 举报状态
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ReportStatus status = ReportStatus.PENDING;

    // 举报时间
    @CreationTimestamp
    @Column(name = "report_time", nullable = false, updatable = false)
    private LocalDateTime reportTime;


    // 空参构造（JPA需要）
    public ArticleReport() {
    }

    // 全参构造（排除自增id和自动填充字段）
    public ArticleReport(Article article, User reporter, String reason, ReportStatus status
    ) {
        this.article = article;
        this.reporter = reporter;
        this.reason = reason;
        this.status = status;

    }
}