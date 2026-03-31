package org.example.backend.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.example.backend.dto.*;
import org.example.backend.model.Article;
import org.example.backend.model.User;
import org.example.backend.model.ResponseStatus;
import org.example.backend.service.ArticleImageService;
import org.example.backend.service.ArticleService;
import org.example.backend.service.ImageUploadService;
import org.example.backend.service.UserService;
import org.example.backend.utils.ApiResponse;
import org.example.backend.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.example.backend.model.Article.ArticleStatus;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@RestController
@RequestMapping("/api/articles")
public class ArticleController {
    @Autowired
    private ArticleService articleService;

    @Autowired
    private ArticleImageService articleImageService;

    @Autowired
    private UserService userService;

    @Autowired
    private ImageUploadService imageUploadService;

    // 获取所有文章
    @GetMapping
    public ResponseEntity<ApiResponse> getArticles(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            HttpServletRequest request
    ) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt"));
            PageResponse<ArticleListResDTO> response = articleService.getAllArticles(pageable,userId);
            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    ResponseStatus.SUCCESS.getMessage(),
                    response
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse> getCategories() {
        try {
            List<CategoryTreeDTO> categories = articleService.getCategoryTree();
            return ResponseEntity.ok(
                    ApiResponse.success(
                            ResponseStatus.SUCCESS.getCode(),
                            ResponseStatus.SUCCESS.getMessage(),
                            categories
                    )
            );
        } catch (Exception e) {
            log.error("获取分类失败", e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(
                            ResponseStatus.BAD_REQUEST.getCode(),
                            e.getMessage()
                    )
            );
        }
    }

    // 搜索文章
    @GetMapping("/search")
    public ResponseEntity<ApiResponse> searchArticles(
            @RequestParam(name = "keyword") String keyword,
            @RequestParam(name = "page", defaultValue = "1") int page
    ) {
        try {
            if (keyword == null || keyword.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "关键字不能为空或仅包含空格"
                ));
            }
            Pageable pageable = PageRequest.of(page - 1, 10);
            Page<Article> articles = articleService.searchArticles(keyword, pageable);
            PageResponse<ArticleResponseDTO> response = PageResponse.fromPage(
                    articles.map(article -> ArticleResponseDTO.fromArticle(article, articleImageService))
            );
            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    ResponseStatus.SUCCESS.getMessage(),
                    response
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 创建文章
    @PostMapping("/createArticle")
    public ResponseEntity<ApiResponse> createArticle(
            @RequestBody ArticleCreateRequestDTO request,
            HttpServletRequest httpServletRequest) {
        try {
            String authorizationHeader = httpServletRequest.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            // 修复：使用 || 而不是 &&，并且先检查 null
            if (authorizationHeader == null || userId==null) {
                return ResponseEntity.ok(ApiResponse.error(
                        ResponseStatus.UNAUTHORIZED.getCode(),  // 建议使用 UNAUTHORIZED 而不是 BAD_REQUEST
                        "请先登录"
                ));
            }

            // 可选：增加请求参数的基础验证
            if (request == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "请求参数不能为空"
                ));
            }
            ArticleDetailDTO dto = articleService.createArticle(
                    request.title(),
                    request.summary(),
                    request.content(),
                    request.coverImage(),
                    ArticleStatus.AUDITING,//
                    request.visibility(),
                    request.categoryId(),
                    request.isOriginal(),
                    request.originalUrl(),
                    userId
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                    ResponseStatus.CREATED.getCode(),
                    ResponseStatus.CREATED.getMessage(),
                    dto
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 获取我的文章
    @GetMapping("/my")
    public ResponseEntity<ApiResponse> getMyArticles(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "status", defaultValue = "ALL") String status,
            @RequestParam(name = "userId") Long userId,
            @RequestParam(name = "keyword", defaultValue = "") String keyword,
            HttpServletRequest request
    ) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long currentUserId = extractUserId(authorizationHeader);
            User user = userService.findByIdReUser(currentUserId);

            if (user.getId().equals(userId)) {
                Page<Article> articles = articleService.getMyArticlesByParams(page - 1, size, status, userId, keyword);
                PageResponse<ArticleResponseDTO> response = PageResponse.fromPage(
                        articles.map(article -> ArticleResponseDTO.fromArticle(article, articleImageService))
                );
                return ResponseEntity.ok(ApiResponse.success(
                        ResponseStatus.SUCCESS.getCode(),
                        ResponseStatus.SUCCESS.getMessage(),
                        response
                ));
            } else {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.FORBIDDEN.getCode(),
                        "你无权查询"
                ));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 修改文章
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse> updateArticle(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> request,
            HttpServletRequest httpServletRequest) {
        try {
            String authorizationHeader = httpServletRequest.getHeader("Authorization");
            String token = null;

            if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
                token = authorizationHeader.substring(7);
            } else {
                return ResponseEntity.ok(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "未获取到token，请先登录"
                ));
            }

            String title = (String) request.get("title");
            String summary = (String) request.get("summary");
            String content = (String) request.get("content");
            String coverImage = (String) request.get("coverImage");
            String status = (String) request.get("status");
            int visibility = (int) request.get("visibility");
            System.out.println("可能错误1通过");
            int categoryId = (int) request.get("categoryId");
            System.out.println("可能错误2通过");
            Boolean isOriginal = (Boolean) request.get("isOriginal");
            System.out.println("可能错误3通过");
            String originalUrl = (String) request.get("originalUrl");

            ArticleDetailDTO dto = articleService.updateArticle(
                    id, title, summary, content, coverImage,
                    status, visibility, String.valueOf(categoryId), isOriginal,
                    originalUrl, token
            );

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    ResponseStatus.SUCCESS.getMessage(),
                    dto
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 获取文章详情
    @GetMapping("/{id}/detail")
    public ResponseEntity<ApiResponse> getArticleDetail(
            @PathVariable("id") Long id,
            HttpServletRequest request) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            ArticleShowDetatilDTO dto = articleService.getArticleDetailById(id, userId);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    ResponseStatus.SUCCESS.getMessage(),
                    dto
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 删除文章
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteArticle(
            @PathVariable("id") Long id,
            HttpServletRequest request
            ) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            articleService.deleteArticle(id, userId);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "文章删除成功"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 点赞文章
    @PostMapping("/{id}/like")
    public ResponseEntity<ApiResponse> likeArticle(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            System.out.println("userid:"+userId);
            String message = articleService.voteArticle(id, true, userId);

            return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    message
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 点踩文章
    @PostMapping("/{id}/dislike")
    public ResponseEntity<ApiResponse> dislikeArticle(
            @PathVariable("id") Long id,
            HttpServletRequest request) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            String message = articleService.voteArticle(id, false, userId);

            return ResponseEntity.status(HttpStatus.OK).body(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    message
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 收藏文章
    @PostMapping("/{id}/collect")
    public ResponseEntity<ApiResponse> collectArticle(
            @PathVariable("id") Long articleId,
            HttpServletRequest request) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            if (userId == null) {
                return ResponseEntity.status(401).body(ApiResponse.error(
                        ResponseStatus.UNAUTHORIZED.getCode(),
                        "请先登录"
                ));
            }

            articleService.collectArticle(articleId, userId);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "收藏成功"
            ));
        } catch (RuntimeException e) {
            System.err.println("收藏文章失败：" + e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 取消收藏文章
    @PostMapping("/{id}/cancel-collect")
    public ResponseEntity<ApiResponse> cancelCollectArticle(
            @PathVariable("id") Long articleId,
            HttpServletRequest request) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            if (userId == null) {
                return ResponseEntity.status(401).body(ApiResponse.error(
                        ResponseStatus.UNAUTHORIZED.getCode(),
                        "请先登录"
                ));
            }

            articleService.cancelCollectArticle(articleId, userId);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "取消收藏成功"
            ));
        } catch (RuntimeException e) {
            System.err.println("取消收藏文章失败：" + e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 检查是否收藏文章
    @GetMapping("/{id}/is-collected")
    public ResponseEntity<ApiResponse> isArticleCollected(
            @PathVariable("id") Long articleId,
            HttpServletRequest request) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            boolean isCollected = articleService.isArticleCollected(articleId, userId);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "查询收藏状态成功",
                    isCollected
            ));
        } catch (Exception e) {
            System.err.println("查询收藏状态失败：" + e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 获取收藏的文章
    @GetMapping("/collected")
    public ResponseEntity<ApiResponse> getCollectedArticles(
            @RequestParam("userId") Long userId,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            HttpServletRequest request
            ) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long findUserId = extractUserId(authorizationHeader);

            if (!Objects.equals(findUserId, userId)) {
                return ResponseEntity.status(403).body(ApiResponse.error(
                        ResponseStatus.FORBIDDEN.getCode(),
                        "无权查询他人的收藏"
                ));
            }

            Sort sort = Sort.by(Sort.Direction.DESC, "createdAt");
            Pageable pageable = PageRequest.of(Math.max(page - 1, 0), size, sort);

            PageResponse<ArticleCollectedDTO> response = articleService.getCollectedArticles(userId, pageable);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "查询收藏列表成功",
                    response
            ));
        } catch (Exception e) {
            System.err.println("查询收藏文章列表失败：" + e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 上传文章图片
    @PostMapping("/images/upload")
    public ResponseEntity<ApiResponse> uploadArticleImage(
            @RequestParam("file") MultipartFile file
    ) {
        try {
            String imagePath = imageUploadService.uploadTempImage(file, "temp_article");
            return new ResponseEntity<>(ApiResponse.success(
                    ResponseStatus.CREATED.getCode(),
                    "图片上传成功",
                    imagePath
            ), HttpStatus.CREATED);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 上传封面图片
    @PostMapping("/images/cover")
    public ResponseEntity<ApiResponse> uploadArticleCover(
            @RequestParam("file") MultipartFile file
    ) {
        try {
            String imagePath = imageUploadService.uploadTempImage(file, "temp_cover");
            return new ResponseEntity<>(ApiResponse.success(
                    ResponseStatus.CREATED.getCode(),
                    "图片上传成功",
                    imagePath
            ), HttpStatus.CREATED);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 删除文章图片
    @DeleteMapping("/{articleId}/images/{imageId}")
    public ResponseEntity<ApiResponse> deleteArticleImage(
            @PathVariable("articleId") Long articleId,
            @PathVariable("imageId") Long imageId
    ) {
        try {
            Map<String, Object> result = articleImageService.deleteImageById(imageId, articleId);
            if ((boolean) result.get("success")) {
                return ResponseEntity.ok(ApiResponse.success(
                        ResponseStatus.SUCCESS.getCode(),
                        "删除图片成功"
                ));
            } else {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "删除图片失败" + result.get("message")
                ));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }


    // ========== 新增：用户举报文章接口 ==========
    @PostMapping("/{id}/report")
    public ResponseEntity<ApiResponse> reportArticle(
            @PathVariable("id") Long articleId,
            @RequestBody Map<String, String> request,
            HttpServletRequest httpServletRequest
    ) {
        try {
            // 1. 提取请求参数并校验
            String reason = request.get("reason");
            String description = request.get("description");

            if (reason == null || reason.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "举报原因不能为空"
                ));
            }
            if (reason.length() > 30) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "原因字数过长（最多30字）"
                ));
            }

            // 2. 获取当前登录用户ID（从Security上下文提取，与问题举报一致）
            String authorizationHeader = httpServletRequest.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            // 3. 调用服务层处理举报逻辑
            articleService.reportArticle(articleId, reason, description, userId);

            // 4. 返回成功响应
            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "举报提交成功，我们将尽快处理"
            ));
        } catch (RuntimeException e) {
            // 5. 处理业务异常
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 提取用户ID
    private Long extractUserId(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return null;
        }

        try {
            String token = authorizationHeader.substring(7);
            return JwtUtils.getUserIdFromToken(token);
        } catch (Exception e) {
            return null;
        }
    }
}