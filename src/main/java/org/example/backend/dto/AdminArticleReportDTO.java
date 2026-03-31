package org.example.backend.dto;

import org.example.backend.model.Article;
import org.example.backend.model.ArticleReport;
import org.example.backend.model.ReportStatus;
import org.example.backend.model.User;
import org.example.backend.service.UserService;

import java.time.LocalDateTime;

/**
 * 管理员后台文章举报列表展示DTO（适配Article仅含userId）
 */
public class AdminArticleReportDTO {
    // 举报核心字段
    private Long reportId;
    private Long articleId;
    private String articleTitle; // 被举报文章标题
    private Long articleUserId; // 被举报文章作者ID（取自Article的userId）
    private String articleAuthorName; // 被举报文章作者昵称（通过UserService查询）
    private Long reporterId;
    private String reporterName; // 举报人昵称
    private String reason; // 举报原因
    private String  description;
    private ReportStatus status; // 举报状态
    private LocalDateTime reportTime; // 举报时间

    // 空参构造（序列化需要）
    public AdminArticleReportDTO() {
    }

    // 全参构造
    public AdminArticleReportDTO(Long reportId, Long articleId, String articleTitle, Long articleUserId,
                                 String articleAuthorName, Long reporterId, String reporterName,
                                 String reason,String description,ReportStatus status, LocalDateTime reportTime) {
        this.reportId = reportId;
        this.articleId = articleId;
        this.articleTitle = articleTitle;
        this.articleUserId = articleUserId;
        this.articleAuthorName = articleAuthorName;
        this.reporterId = reporterId;
        this.reporterName = reporterName;
        this.reason = reason;
        this.description = description;
        this.status = status;
        this.reportTime = reportTime;
    }

    // 核心：从ArticleReport实体转换为DTO（新增UserService参数，用于查询作者和举报人名称）
    public static AdminArticleReportDTO fromArticleReport(ArticleReport report, UserService userService) {
        if (report == null) {
            return null;
        }

        // 1. 提取被举报文章信息（适配Article仅含userId）
        Article article = report.getArticle();
        Long articleId = null;
        String articleTitle = "已删除文章";
        Long articleUserId = null;
        String articleAuthorName = "未知用户";

        if (article != null) {
            articleId = article.getId();
            articleTitle = article.getTitle();
            articleUserId = article.getUserId();

            // 调用UserService查询文章作者名称
            if (articleUserId != null && userService != null) {
                User articleAuthor = userService.findUserById(articleUserId);
                if (articleAuthor != null) {
                    articleAuthorName = articleAuthor.getNickname();
                }
            }
        }

        // 2. 提取举报人信息
        Long reporterId = null;
        String reporterName = "未知用户";
        User reporter = report.getReporter();

        if (reporter != null) {
            reporterId = reporter.getId();
            // 直接从reporter实体获取名称（或也可通过UserService查询，保持一致性）
            reporterName = reporter.getNickname();
            // 若需统一通过UserService查询，可替换为：
            // if (reporterId != null && userService != null) {
            //     User reporterUser = userService.findUserById(reporterId);
            //     if (reporterUser != null) reporterName = reporterUser.getName();
            // }
        }
        return new AdminArticleReportDTO(
                report.getId(),
                articleId,
                articleTitle,
                articleUserId,
                articleAuthorName,
                reporterId,
                reporterName,
                report.getReason(),
                report.getDescription(),
                report.getStatus(),
                report.getReportTime()
        );
    }

    // Getter和Setter（全字段，方便前端获取数据）
    public Long getReportId() {
        return reportId;
    }

    public void setReportId(Long reportId) {
        this.reportId = reportId;
    }

    public Long getArticleId() {
        return articleId;
    }

    public void setArticleId(Long articleId) {
        this.articleId = articleId;
    }

    public String getArticleTitle() {
        return articleTitle;
    }

    public void setArticleTitle(String articleTitle) {
        this.articleTitle = articleTitle;
    }

    public Long getArticleUserId() {
        return articleUserId;
    }

    public void setArticleUserId(Long articleUserId) {
        this.articleUserId = articleUserId;
    }

    public String getArticleAuthorName() {
        return articleAuthorName;
    }

    public void setArticleAuthorName(String articleAuthorName) {
        this.articleAuthorName = articleAuthorName;
    }

    public Long getReporterId() {
        return reporterId;
    }

    public void setReporterId(Long reporterId) {
        this.reporterId = reporterId;
    }

    public String getReporterName() {
        return reporterName;
    }

    public void setReporterName(String reporterName) {
        this.reporterName = reporterName;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public ReportStatus getStatus() {
        return status;
    }

    public void setStatus(ReportStatus status) {
        this.status = status;
    }

    public LocalDateTime getReportTime() {
        return reportTime;
    }

    public void setReportTime(LocalDateTime reportTime) {
        this.reportTime = reportTime;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}