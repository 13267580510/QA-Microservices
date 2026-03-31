package org.example.qa.controller;
import org.example.qa.dto.*;
import org.example.qa.model.ReasonStatus;
import org.example.qa.service.ImageUploadService;
import org.example.qa.service.QuestionService;
import org.example.qa.service.UserClientService;
import org.example.qa.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;

import org.example.qa.dto.ApiResponse;
import org.example.qa.dto.PageResponse;
import org.example.qa.model.ResponseStatus;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/qa/questions")
public class QuestionController {
    
    @Autowired
    private QuestionService questionService;
    
    @Autowired
    private UserClientService userClientService;
    @Autowired
    private ImageUploadService imageService;


    @PostMapping("/createQuestion")
    public ResponseEntity<ApiResponse> createQuestion(
            @RequestBody QuestionCreateRequestDTO request,
            HttpServletRequest httpServletRequest) {
        try {
            String authorizationHeader = httpServletRequest.getHeader("Authorization");
            String token = null;
            if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
                // 提取 token
                token = authorizationHeader.substring(7);
            }else{
                return ResponseEntity.ok(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "未获取到token，请先登录"
                ));
            }
            // 1. 从请求头获取Authorization并解析用户ID
            Long userId = extractUserId(authorizationHeader);
            QuestionDetailDTO dto = questionService.createQuestion(
                    request.title(),
                    request.content(),
                    token,
                    request.categoryId(),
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

    @GetMapping("/{id}/detail")
    public ResponseEntity<ApiResponse> getQuestionDetail(
            @PathVariable("id") Long id,
            HttpServletRequest request) {

        // 1. 从请求头获取Authorization并解析用户ID
        String authorizationHeader = request.getHeader("Authorization");
        Long userId = extractUserId(authorizationHeader);

        // 2. 调用改造后的service方法，传入用户ID
        QuestionDetailDTO questionDetailDTO = questionService.getQuestionDetailById(id, userId);

        return ResponseEntity.ok(ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                questionDetailDTO
        ));
    }

    @GetMapping("/getHotQuestions")
    public ResponseEntity<ApiResponse> getHotQuestions(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            HttpServletRequest request
    ) {
        try {
            System.out.println("问题列表请求");
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            UserInfoDTO user = userClientService.findById(userId).orElseThrow(()->new RuntimeException("未查询到该用户"));
            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdTime"));
            PageResponse<QuestionListResDTO> response = questionService.getHotQuestions(pageable,user);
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

    @GetMapping("/search")
    public ResponseEntity<ApiResponse> searchQuestions(
            @RequestParam(name = "keyword") String keyword,
            @RequestParam(name = "page", defaultValue = "1") int page,
            HttpServletRequest request
    ) {
        try {
            if (keyword == null || keyword.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "关键字不能为空或仅包含空格"
                ));
            }
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            Pageable pageable = PageRequest.of(page - 1, 10);
            PageResponse<QuestionListResDTO> response = questionService.searchQuestions(keyword, pageable,userId);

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

    @GetMapping
    public ResponseEntity<ApiResponse> getQuestions(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            HttpServletRequest request
    ) {
        try {
            System.out.println("问题列表请求");
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdTime"));
            PageResponse<QuestionListResDTO> response = questionService.getAllQuestions(pageable,userId);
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

    @GetMapping("/my")
    public ResponseEntity<ApiResponse> getUserQuestions(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            HttpServletRequest request) {
        try {
            // 1. 解析token，获取当前登录用户ID
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            // 3. 构建分页参数（page从0开始，前端传1对应后端0，与参考代码一致）
            Pageable pageable = PageRequest.of(page - 1, size);

            // 4. 调用Service查询用户问题（返回 PageResponse<QuestionResponseDTO>）
            PageResponse<QuestionSelfResDTO> userQuestionPage = questionService.getUserQuestions(userId, pageable);

            // 5. 返回结果（沿用统一 ApiResponse 格式）
            return ResponseEntity.ok(ApiResponse.success(
                    200,
                    "获取用户问题成功",
                    userQuestionPage
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(ApiResponse.error(
                    500,
                    "获取用户问题时发生错误: " + e.getMessage()
            ));
        }
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse> updateQuestion(@PathVariable("id") Long id,
                                                      @RequestBody Map<String, Object> request,
                                                      HttpServletRequest httpServletRequest) {
        try {
            String authorizationHeader = httpServletRequest.getHeader("Authorization");
            String token = null;
            if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
                // 提取 token
                token = authorizationHeader.substring(7);
            }else{
                return ResponseEntity.ok(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "未获取到token，请先登录"
                ));
            }

            String title = (String) request.get("title");
            String content = (String) request.get("content");
            String categoryId = String.valueOf(request.get("categoryId"));
            QuestionDetailDTO dto= questionService.updateQuestion(id, title, content, categoryId,token);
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
    public ResponseEntity<ApiResponse> deleteQuestion(@PathVariable("id") Long id,
                                                      HttpServletRequest request) {
        try {
            // 1. 解析token，获取当前登录用户名
            String authorizationHeader = request.getHeader("Authorization");
            String token = authorizationHeader.substring(7);
            Long userId = JwtUtils.getUserIdFromToken(token);
            UserInfoDTO user = userClientService.findById(userId)
                    .orElseThrow(() -> new RuntimeException("用户不存在"));
            
            questionService.deleteQuestion(id, user);
            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "问题删除成功"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }
    
    // 标记回答为解决答案
    @PostMapping("/{questionId}/mark-solved/{answerId}")
    public ResponseEntity<ApiResponse> markAnswerAsSolved(
            @PathVariable("questionId") Long questionId,
            @PathVariable("answerId") Long answerId,
            HttpServletRequest request) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            QuestionDetailDTO dto = questionService.markAnswerAsSolved(questionId, answerId, userId);
            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "回答已标记为解决答案",
                    dto
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    // 取消标记解决答案
    @PostMapping("/{questionId}/unmark-solved")
    public ResponseEntity<ApiResponse> unmarkAnswerAsSolved(
            @PathVariable("questionId") Long questionId,
            HttpServletRequest request) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            QuestionDetailDTO dto = questionService.unmarkAnswerAsSolved(questionId, userId);
            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "解决答案标记已取消",
                    dto
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    
    @PostMapping("/{id}/report")
    public ResponseEntity<ApiResponse> reportQuestion(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> request,
            HttpServletRequest httpServletRequest) {
        try {
            String reason = request.get("reason");
            String description = request.get("description");
            if(reason != null && reason.length()>30){
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "原因字数过长"
                ));
            }
            if (reason == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "举报原因不能为空"
                ));
            }
            String authorizationHeader = httpServletRequest.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            questionService.reportQuestion(id, ReasonStatus.valueOf(reason), description, userId);
            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "举报提交成功，我们将尽快处理"
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<ApiResponse> likeQuestion(@PathVariable("id") Long id,
                                                    HttpServletRequest request) {
        try {
            System.out.println("接收到点赞请求");
            String authorizationHeader = request.getHeader("Authorization");
            String token = authorizationHeader.substring(7);
            Long userId = JwtUtils.getUserIdFromToken(token);
            System.out.println("开始调用认证服务请求，通过用户id获取用户信息");
            UserInfoDTO user = userClientService.findById(userId)
                    .orElseThrow(() -> new RuntimeException("用户不存在"));
            
            String message = questionService.voteQuestion(id, true, user);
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

    @PostMapping("/{id}/dislike")
    public ResponseEntity<ApiResponse> dislikeQuestion(@PathVariable("id") Long id,
                                                       HttpServletRequest request) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            String token = authorizationHeader.substring(7);
            Long userId = JwtUtils.getUserIdFromToken(token);
            UserInfoDTO user = userClientService.findById(userId)
                    .orElseThrow(() -> new RuntimeException("用户不存在"));
            
            String message = questionService.voteQuestion(id, false, user);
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

    @PostMapping("/images/upload")
    public ResponseEntity<ApiResponse> uploadQuestionImage(
            @RequestParam("file") MultipartFile file
    ) {
        try {
            System.out.println("接收到图片上传请求");
            String imagePath = imageService.uploadTempImage(file,"temp_question");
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

    @PostMapping("/images/Cover")
    public ResponseEntity<ApiResponse> uploadQuestionCover (
            @RequestParam("file") MultipartFile file
    ) {
        try {
            // 这里需要调用图片上传服务
            // String imagePath = uploadService.uploadTempImage(file,"temp_cover");
            // 暂时返回固定路径，需要根据实际实现调整
            String imagePath = "/uploads/temp_cover/" + file.getOriginalFilename();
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

    /**
     * 收藏问题
     */
    @PostMapping("/{id}/collect")
    public ResponseEntity<ApiResponse> collectQuestion(
            @PathVariable("id") Long questionId,
            HttpServletRequest request) {
        try {
            // 1. 解析用户ID（复用工具方法）
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ResponseEntity.status(401).body(ApiResponse.error(
                        ResponseStatus.UNAUTHORIZED.getCode(),
                        "请先登录"
                ));
            }

            // 2. 调用收藏方法
            questionService.collectQuestion(questionId, userId);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "收藏成功"
            ));
        } catch (RuntimeException e) {
            // 优化：增加日志打印，便于排查问题
            System.err.println("收藏问题失败：" + e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    /**
     * 取消收藏问题
     */
    @PostMapping("/{id}/uncollect")
    public ResponseEntity<ApiResponse> cancelCollectQuestion(
            @PathVariable("id") Long id,
            HttpServletRequest request) {
        try {
            // 1. 解析用户ID
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ResponseEntity.status(401).body(ApiResponse.error(
                        ResponseStatus.UNAUTHORIZED.getCode(),
                        "请先登录"
                ));
            }

            // 2. 调用取消收藏方法
            questionService.cancelCollectQuestion(id, userId);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "取消收藏成功"
            ));
        } catch (RuntimeException e) {
            System.err.println("取消收藏问题失败：" + e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    /**
     * 检查用户是否收藏了某个问题
     */
    @GetMapping("/{id}/is-collected")
    public ResponseEntity<ApiResponse> isQuestionCollected(
            @PathVariable("id") Long questionId,
            HttpServletRequest request) {
        try {
            // 1. 解析用户ID
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            // 2. 检查收藏状态
            boolean isCollected = questionService.isQuestionCollected(questionId, userId);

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

    /**
     * 查询用户收藏的所有问题
     */
    @GetMapping("/collected")
    public ResponseEntity<ApiResponse> getCollectedQuestions(
            @RequestParam("userId") Long userId,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            HttpServletRequest request
    ) {
        try {
            // 1. 权限校验：只能查询自己的收藏
            String authorizationHeader = request.getHeader("Authorization");
            Long currentUserId = extractUserId(authorizationHeader);
            if (!Objects.equals(currentUserId, userId)) {
                return ResponseEntity.status(403).body(ApiResponse.error(
                        ResponseStatus.FORBIDDEN.getCode(),
                        "无权查询他人的收藏"
                ));
            }

            Sort sort = Sort.by(Sort.Direction.DESC, "createdTime");
            Pageable pageable = PageRequest.of(Math.max(page - 1, 0), size, sort); // 防负数页码

            // 3. 调用查询方法
            PageResponse<QuestionCollectedDTO> response = questionService.getCollectedQuestions(userId, pageable);

            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "查询收藏列表成功",
                    response
            ));
        } catch (Exception e) {
            System.err.println("查询收藏问题列表失败：" + e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    
    @GetMapping("/categories")
    public ResponseEntity<ApiResponse> getCategories() {
        try {
            List<CategoryTreeDTO> categories = questionService.getCategoryTree();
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
    
    // 请求体类
    static class QuestionCreateRequest {
        private String title;
        private String content;
        private Long userId;
        private String username;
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
        public List<String> getImageUrls() { return imageUrls; }
        public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }
    }
    
    static class QuestionUpdateRequest {
        private String title;
        private String content;
        
        // getters and setters
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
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
            String token = authorizationHeader.substring(7);
            return JwtUtils.getUserIdFromToken(token);
        } catch (Exception e) {
            return null;
        }
    }
}
