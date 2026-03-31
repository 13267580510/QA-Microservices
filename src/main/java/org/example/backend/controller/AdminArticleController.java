package org.example.backend.controller;

import org.example.backend.dto.AdminArticleListDTO;
import org.example.backend.dto.AdminArticleReportDTO;
import org.example.backend.dto.PageResponse;
import org.example.backend.model.*;
import org.example.backend.model.ResponseStatus;
import org.example.backend.service.AdminArticleService;
import org.example.backend.service.ArticleService;
import org.example.backend.service.UserService;
import org.example.backend.utils.ApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors; 

@RestController
@RequestMapping("/api/admin/articles")
public class AdminArticleController {

    @Autowired
    private AdminArticleService adminArticleService;
    @Autowired
    private UserService userService;
    // 获取文章列表（支持状态、时间、模糊查询）
    @GetMapping
    public ResponseEntity<ApiResponse> getArticleList(
            @RequestParam(name = "status", required = false) ArticleStatus status,
            @RequestParam(name = "isReported", required = false) Boolean isReported,
            @RequestParam(name = "authorId", required = false) Long authorId,
            @RequestParam(name = "title", required = false) String title,
            @RequestParam(name = "summary", required = false) String summary,
            @RequestParam(name = "startTime", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(name = "endTime", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size
    ) {
        try {
            Pageable pageable = PageRequest.of(page - 1, size);
            Page<Article> articles = adminArticleService.getArticleListWithPagination(
                    status, isReported, authorId, title, summary, startTime, endTime, pageable);


            // 修复：将方法引用改为lambda表达式，手动传入userService（解决双参数不兼容问题）
            List<AdminArticleListDTO> articleDTOs = articles.getContent().stream()
                    .map(article -> AdminArticleListDTO.fromArticle(article,userService)) // 关键修改
                    .collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("data", articleDTOs);
            response.put("total", articles.getTotalElements());
            response.put("pages", articles.getTotalPages());
            response.put("page", articles.getNumber() + 1);
            response.put("size", size);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    ResponseStatus.SUCCESS.getMessage(),
                    response
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BUSINESS_ERROR.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 审核文章
    @PutMapping("/{articleId}/review")
    public ApiResponse reviewArticle(@PathVariable("articleId") Long articleId, @RequestParam("approved") boolean approved) {
        return adminArticleService.reviewArticle(articleId, approved);
    }

    // 删除文章
    @DeleteMapping("/{articleId}")
    public ApiResponse deleteArticle(@PathVariable("articleId") Long articleId) {
        return adminArticleService.deleteArticle(articleId);
    }

    // 获取文章举报列表
    @GetMapping("/reports")
    public ResponseEntity<ApiResponse> getArticleReportList(
            @RequestParam(name = "status", required = false) ReportStatus status,
            @RequestParam(name = "startTime", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(name = "endTime", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(name = "articleId", required = false) Long articleId,
            @RequestParam(name = "reporterId", required = false) Long reporterId,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size
    ) {
        try {
            Pageable pageable = PageRequest.of(page - 1, size);
            Page<AdminArticleReportDTO> dtoPage = adminArticleService.getArticleReportListDTO(
                    status, startTime, endTime, articleId, reporterId, pageable);

            PageResponse<AdminArticleReportDTO> pageResponse = PageResponse.fromPage(dtoPage);
            ApiResponse apiResponse = new ApiResponse(
                    ResponseStatus.SUCCESS.getCode(),
                    true,
                    "获取成功",
                    pageResponse
            );
            return ResponseEntity.ok(apiResponse);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(
                    new ApiResponse(ResponseStatus.INTERNAL_SERVER_ERROR.getCode(), false, e.getMessage(), null)
            );
        }
    }

    // 处理文章举报
    @PutMapping("/reports/{reportId}/review")
    public ApiResponse reviewReport(@PathVariable("reportId") Long reportId, @RequestParam("approved") boolean approved) {
        return adminArticleService.reviewReport(reportId, approved);
    }
}