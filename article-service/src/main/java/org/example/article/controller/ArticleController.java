package org.example.article.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.example.article.dto.*;
import org.example.article.model.*;
import org.example.article.service.ArticleImageService;
import org.example.article.service.ArticleService;
import org.example.article.service.ImageUploadService;
import org.example.article.service.UserClientService;
import org.example.article.utils.JwtUtils;
import org.example.common.Res.ApiResponse;
import org.example.common.Res.PageResponse;
import org.example.common.Res.ResponseStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/article")
public class ArticleController {
    
    @Autowired
    private ArticleService articleService;
    @Autowired
    private ImageUploadService imageUploadService;
    @Autowired
    private UserClientService userClientService;
    @Autowired
    private ArticleImageService articleImageService;
    @PostMapping("/create")
    public ResponseEntity<ApiResponse> createArticle(
            @RequestBody ArticleCreateRequestDTO request,
            HttpServletRequest httpServletRequest){
        String authorizationHeader = httpServletRequest.getHeader("Authorization");
        Long userId = extractUserId(authorizationHeader);
        System.out.println("从请求头中提取的userId: " + userId);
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
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage()
                )
            );
    }

    // 获取文章详情
    @GetMapping("/{id}/detail")
    public ResponseEntity<ApiResponse> getArticleDetail(
            @PathVariable("id") Long id,
            HttpServletRequest request) {
        try {
            System.out.println("接收到获取文章详情的请求");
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


    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getArticle(@PathVariable Long id) {
        Article article = articleService.getArticleById(id);
        if (article == null) {
            return ResponseEntity.notFound().build();
        }
        
        List<ArticleImage> images = articleService.getArticleImages(id);
        
        // return ResponseEntity.ok(Map.of(
        //     "article", article,
        //     "images", images
        // ));
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                Map.of(
                        "article", article,
                        "images", images
                    )
                )
            );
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
            System.out.println("错误："+e.getMessage());
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(
                            ResponseStatus.BAD_REQUEST.getCode(),
                            e.getMessage()
                    )
            );
        }
    }

    @GetMapping
    public ResponseEntity<ApiResponse> getArticles(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        System.out.println("收到获取文章的请求，开始执行");
        // 调用新的 getAllArticles 方法，支持所有条件组合
        Page<Article> articles = articleService.getAllArticles(
                keyword, userId, categoryId, sort, page, size
        );

//        if (keyword != null) {
//            articles = articleService.searchArticles(keyword, pageable);
//        } else if (userId != null) {
//            articles = articleService.getArticlesByUserId(userId, pageable);
//        } else if (categoryId != null) {
//            articles = articleService.getArticlesByCategoryId(categoryId, pageable);
//        } else if ("viewed".equals(sort)) {
//            articles = articleService.getMostViewedArticles(pageable);
//        } else if ("voted".equals(sort)) {
//            articles = articleService.getMostVotedArticles(pageable);
//        } else {
//            articles = articleService.getAllArticles(pageable);
//        }
//
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                articles
                )
            );
    }
    
    @GetMapping("/all")
    public ResponseEntity<ApiResponse> getAllArticles(
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        // 调用无查询条件的获取所有文章方法
        Page<Article> articles = articleService.getAllArticlesWithoutConditions(sort, page-1, size);
        
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                articles
                )
            );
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
    
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteArticle(@PathVariable Long id) {
        articleService.deleteArticle(id);
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                null
                )
            );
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

    
    @PostMapping("/{id}/collect")
    public ResponseEntity<ApiResponse> collectArticle(@PathVariable("id") Long id,  HttpServletRequest request) {
        String authorizationHeader = request.getHeader("Authorization");
        Long userId = extractUserId(authorizationHeader);
        articleService.collectArticle(id, userId);
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                null
                )
            );
    }
    
    @PostMapping("/{id}/uncollect")
    public ResponseEntity<ApiResponse> uncollectArticle(@PathVariable("id") Long id, HttpServletRequest request) {
        String authorizationHeader = request.getHeader("Authorization");
        Long userId = extractUserId(authorizationHeader);
        articleService.uncollectArticle(id,userId );
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                null
                )
            );
    }
    
    @GetMapping("/collected")
    public ResponseEntity<ApiResponse> getCollectedArticles(
            @RequestParam("userId") Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page-1, size);
        Page<ArticleCollect> collectedArticles = articleService.getCollectedArticles(userId, pageable);
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                collectedArticles
                )
            );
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
            User user = userClientService.findById(currentUserId).get();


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

    
    // 请求体类
    static class ArticleCreateRequest {
        private String title;
        private String content;
        private Long userId;
        private String username;
        private Long categoryId;
        private String categoryName;
        private List<String> imageUrls;
        
        // getters and setters
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public Long getCategoryId() { return categoryId; }
        public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
        public List<String> getImageUrls() { return imageUrls; }
        public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }
    }
    
    static class ArticleUpdateRequest {
        private String title;
        private String content;
        private Long categoryId;
        private String categoryName;
        
        // getters and setters
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public Long getCategoryId() { return categoryId; }
        public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    }
    
    static class VoteRequest {
        private Long userId;
        private Integer voteType;
        
        // getters and setters
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public Integer getVoteType() { return voteType; }
        public void setVoteType(Integer voteType) { this.voteType = voteType; }
    }
    
    static class CollectRequest {
        private Long userId;
        
        // getters and setters
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
    }

    /**
     * 从Authorization头中提取用户ID
     */
    private Long extractUserId(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return null;
        }

        try {
            System.out.println("authorizationHeader:"+authorizationHeader);
            String token = authorizationHeader.substring(7);
            System.out.println("token:"+token);
            return JwtUtils.getUserIdFromToken(token);
        } catch (Exception e) {
            return null;
        }
    }
}
