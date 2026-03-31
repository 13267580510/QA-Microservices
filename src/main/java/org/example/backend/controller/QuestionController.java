package org.example.backend.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.example.backend.dto.*;
import org.example.backend.model.Question;
import org.example.backend.model.QuestionImage;
import org.example.backend.model.User;
import org.example.backend.model.ResponseStatus;
import org.example.backend.repository.AnswerCommentRepository;
import org.example.backend.repository.AnswerImageRepository;
import org.example.backend.repository.QuestionImageRepository;
import org.example.backend.repository.QuestionVoteRepository;
import org.example.backend.service.*;
import org.example.backend.utils.ApiResponse;
import org.example.backend.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/questions")
public class QuestionController {
    @Autowired
    private QuestionService questionService;

    @Autowired
    private QuestionVoteRepository questionVoteRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private QuestionImageService questionImageService;

    @Autowired
    private ImageUploadService uploadService;

    @Autowired
    private QuestionImageRepository questionImageRepository;

    @Autowired
    private AnswerImageRepository answerImageRepository;

    @Autowired
    private AnswerCommentRepository answerCommentRepository;


    @GetMapping
    public ResponseEntity<ApiResponse> getQuestions(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size
    ) {
        try {
            System.out.println("问题列表请求");
            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdTime"));
            PageResponse<QuestionResponseDTO> response = questionService.getAllQuestions(pageable);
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


    @GetMapping("/getHotQuestions")
    public ResponseEntity<ApiResponse> getHotQuestions(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size
    ) {
        try {
            System.out.println("问题列表请求");
            Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdTime"));
            PageResponse<QuestionResponseDTO> response = questionService.getHotQuestions(pageable);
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
            Page<Question> questions = questionService.searchQuestions(keyword, pageable);
            PageResponse<QuestionResponseDTO> response = PageResponse.fromPage(
                    questions.map(question -> QuestionResponseDTO.fromQuestion(question, questionImageService))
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
            PageResponse<QuestionResponseDTO> userQuestionPage = userService.getUserQuestions(userId, pageable);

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
//    public ResponseEntity<ApiResponse> getMyQuestions(
//            @RequestParam(name = "page", defaultValue = "1") int page,
//            @RequestParam(name = "page", defaultValue = "10") int size,
//            @RequestParam(name = "status", defaultValue = "ALL") String status,
//            @RequestParam(name = "userId") Long userId,
//            @RequestParam(name = "keyword", defaultValue = "") String keyword,
//            HttpServletRequest request
//    ) {
//        try {
//            String authorizationHeader = request.getHeader("Authorization");
//            Long currentUserId = extractUserId(authorizationHeader);
//            if (currentUserId.equals(userId)) {
//                Page<Question> questions = questionService.getMyQuestionsByParams(page-1, size, status, userId, keyword);
//                PageResponse<QuestionResponseDTO> response = PageResponse.fromPage(
//                        questions.map(question -> QuestionResponseDTO.fromQuestion(question, questionImageService))
//                );
//                return ResponseEntity.ok(ApiResponse.success(
//                        ResponseStatus.SUCCESS.getCode(),
//                        ResponseStatus.SUCCESS.getMessage(),
//                        response
//                ));
//            } else {
//                return ResponseEntity.badRequest().body(ApiResponse.error(
//                        ResponseStatus.FORBIDDEN.getCode(),
//                        "你无权查询"
//                ));
//            }
//        } catch (Exception e) {
//            return ResponseEntity.badRequest().body(ApiResponse.error(
//                    ResponseStatus.BAD_REQUEST.getCode(),
//                    e.getMessage()
//            ));
//        }
//    }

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
            String categoryId = (String) request.get("categoryId");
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

    @GetMapping("/{id}/detail")
    public ResponseEntity<ApiResponse> getQuestionDetail(
            @PathVariable("id") Long id,
            HttpServletRequest request) { // 新增HttpServletRequest参数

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

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteQuestion(@PathVariable("id") Long id) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String username = authentication.getName();
            questionService.deleteQuestion(id, username);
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
            @PathVariable("answerId") Long answerId
    ) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            User user = userService.findByUsername(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("用户不存在"));
            Long userId = user.getId();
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
            @PathVariable("questionId") Long questionId
    ) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            User user = userService.findByUsername(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("用户不存在"));
            Long userId = user.getId();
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
            if(reason.length()>30){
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

            questionService.reportQuestion(id, reason, description, userId);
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

    @PutMapping("/{id}/report")
    public ResponseEntity<ApiResponse> updateQuestionReport(
            @PathVariable("id") Long reportId,
            @RequestBody Map<String, String> request
    ) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String username = authentication.getName();
            String reason = request.get("reason");
            String description = request.get("description");
            if (reason == null || description == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "举报原因和详情不能为空"
                ));
            }
            questionService.updateQuestionReport(reportId, reason, description, username);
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
    public ResponseEntity<ApiResponse> likeQuestion(@PathVariable("id") Long id) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String username = authentication.getName();
            String message = questionService.voteQuestion(id, true, username);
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
    public ResponseEntity<ApiResponse> dislikeQuestion(@PathVariable("id") Long id) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String message = questionService.voteQuestion(id, false, authentication.getName());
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
            String imagePath = uploadService.uploadTempImage(file,"temp_question");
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
            String imagePath = uploadService.uploadTempImage(file,"temp_cover");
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

    @DeleteMapping("/{questionId}/images/{imageId}")
    public ResponseEntity<ApiResponse> deleteQuestionImage(
            @PathVariable("questionId") Long questionId,
            @PathVariable("imageId") Long imageId
    ) {
        try {
            Map<String, Object> result = questionImageService.deleteImageById(imageId, questionId);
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

    // ========== 问题收藏相关接口 ==========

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

            // 2. 调用收藏方法（适配解耦后的Service，无改动）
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
    @PostMapping("/{id}/cancel-collect")
    public ResponseEntity<ApiResponse> cancelCollectQuestion(
            @PathVariable("id") Long questionId,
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
            questionService.cancelCollectQuestion(questionId, userId);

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

            // 2. 检查收藏状态（适配解耦后的Service）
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

            // 3. 调用查询方法（适配解耦后的Service）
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