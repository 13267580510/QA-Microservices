package org.example.article.service;


import jakarta.persistence.EntityNotFoundException;
import org.example.article.dto.AdminArticleReportDTO;
import org.example.article.model.Article;
import org.example.article.model.ArticleReport;
import org.example.article.model.ArticleStatus;
import org.example.article.model.ReportStatus;
import org.example.article.repository.ArticleReportRepository;
import org.example.article.repository.ArticleRepository;
import org.example.common.Res.ApiResponse;
import org.example.common.Res.ResponseStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class AdminArticleService {

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private ArticleReportRepository articleReportRepository;

    @Autowired
    private UserClientService userClientService;




    // 获取文章列表（分页+多条件筛选）
    public Page<Article> getArticleListWithPagination(
            ArticleStatus status, Boolean isReported, Long authorId,
            String title, String summary, LocalDateTime startTime, LocalDateTime endTime, Pageable pageable) {
        if (title != null) title = "%" + title + "%";
        if (summary != null) summary = "%" + summary + "%";
        return articleRepository.findArticles(status, authorId, title, summary, startTime, endTime, pageable);
    }

    // 审核文章
    public ApiResponse reviewArticle(Long articleId, boolean approved) {
        try {
            Optional<Article> optionalArticle = articleRepository.findById(articleId);
            if (optionalArticle.isPresent()) {
                Article article = optionalArticle.get();
                if (article.getStatus() == ArticleStatus.AUDITING) {
                    if (approved) {
                        article.setStatus(ArticleStatus.PUBLISHED);
                    } else {
                        article.setStatus(ArticleStatus.AUDIT_FAILED);
                    }
                    articleRepository.save(article);
                    String message = approved ? "你的文章已通过审核并发布。" : "你的文章未通过审核，请修改后重新提交。";
//                    notifyUser(article.getUserId(), message);
                    return ApiResponse.success(ResponseStatus.SUCCESS.getCode(), message);
                } else {
                    return ApiResponse.error(ResponseStatus.BAD_REQUEST.getCode(), "文章状态不是审核中，无法审核");
                }
            } else {
                return ApiResponse.error(ResponseStatus.NOT_FOUND.getCode(), "未找到该文章，无法审核");
            }
        } catch (Exception e) {
            return ApiResponse.error(ResponseStatus.INTERNAL_SERVER_ERROR.getCode(), "文章审核失败：" + e.getMessage());
        }
    }

    // 删除文章
    public ApiResponse deleteArticle(Long articleId) {
        try {
            Article article = articleRepository.findById(articleId)
                    .orElseThrow(() -> new EntityNotFoundException("文章不存在，ID: " + articleId));

            articleRepository.delete(article);

//            notifyUser(article.getUserId(), "你的文章已被管理员删除。");
            return ApiResponse.success(ResponseStatus.SUCCESS.getCode(), "文章删除成功");
        } catch (EntityNotFoundException e) {
            return ApiResponse.error(ResponseStatus.NOT_FOUND.getCode(), e.getMessage());
        } catch (Exception e) {
            return ApiResponse.error(ResponseStatus.INTERNAL_SERVER_ERROR.getCode(), "文章删除失败：" + e.getMessage());
        }
    }

    // 获取举报列表
    public Page<ArticleReport> getArticleReportList(
            ReportStatus status, LocalDateTime startTime, LocalDateTime endTime,
            Long articleId, Long reporterId, Pageable pageable) {
        return articleReportRepository.findArticleReports(status, startTime, endTime, articleId, reporterId, pageable);
    }

    // 转换为DTO分页
    public Page<AdminArticleReportDTO> getArticleReportListDTO(
            ReportStatus status, LocalDateTime startTime, LocalDateTime endTime,
            Long articleId, Long reporterId, Pageable pageable) {
        Page<ArticleReport> reportPage = getArticleReportList(status, startTime, endTime, articleId, reporterId, pageable);
        return reportPage.map(report -> AdminArticleReportDTO.fromArticleReport(report, (userClientService.findById(report.getArticle().getId())).get()));

    }

    // 处理举报
    public ApiResponse reviewReport(Long reportId, boolean approved) {
        try {
            Optional<ArticleReport> optionalReport = articleReportRepository.findById(reportId);
            if (optionalReport.isPresent()) {
                ArticleReport report = optionalReport.get();
                if (report.getStatus() == ReportStatus.PENDING) {
                    Article article = report.getArticle();
                    if (approved) {
                        report.setStatus(ReportStatus.APPROVED);
                        article.setStatus(ArticleStatus.AUDITING);
//                        notifyUser(article.getUserId(), "你的文章被举报，已进入审核状态，请检查并整改。");
                    } else {
                        report.setStatus(ReportStatus.REJECTED);
//                        notifyUser(report.getReporter().getId(), "你的举报未通过审核，举报无效。");
                    }
                    articleReportRepository.save(report);
                    articleRepository.save(article);
                    return ApiResponse.success(ResponseStatus.SUCCESS.getCode(), "举报处理成功");
                } else {
                    return ApiResponse.error(ResponseStatus.BAD_REQUEST.getCode(), "举报状态不是待处理，无法审核");
                }
            } else {
                return ApiResponse.error(ResponseStatus.NOT_FOUND.getCode(), "未找到该举报，无法审核");
            }
        } catch (Exception e) {
            return ApiResponse.error(ResponseStatus.INTERNAL_SERVER_ERROR.getCode(), "举报处理失败：" + e.getMessage());
        }
    }

//    // 通知用户
//    private void notifyUser(Long userId, String message) {
//        adminNotificationService.publishNotificationToUser(userId, message);
//    }
}