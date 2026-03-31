package org.example.qa.controller;


import jakarta.servlet.http.HttpServletRequest;
import org.example.qa.dto.ApiResponse;
import org.example.qa.model.ResponseStatus;
import org.example.qa.model.Answer;
import org.example.qa.model.AnswerComment;
import org.example.qa.model.AnswerImage;
import org.example.qa.service.AnswerCommentService;
import org.example.qa.service.AnswerService;
import org.example.qa.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/qa/answers")
public class AnswerController {
    
    @Autowired
    private AnswerService answerService;

    @Autowired
    private AnswerCommentService answerCommentService;
    @PostMapping("/create")
    public ResponseEntity<ApiResponse> createAnswer(@RequestBody AnswerCreateRequest request) {
        Answer answer = new Answer();
        answer.setContent(request.getContent());
        answer.setCreatedTime(LocalDateTime.now());
        
        // 需要设置 question 和 author 关联
        Answer createdAnswer = answerService.createAnswer(
            answer, 
            request.getQuestionId(), 
            request.getUserId(), 
            request.getImageUrls()
        );
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.CREATED.getCode(),
                ResponseStatus.CREATED.getMessage(),
                createdAnswer
                )
            );
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getAnswer(@PathVariable Long id) {
        Answer answer = answerService.getAnswerById(id);
        if (answer == null) {
            return ResponseEntity.notFound().build();
        }
        
        List<AnswerImage> images = answerService.getAnswerImages(id);
        List<AnswerComment> comments = answerService.getCommentsByAnswerId(id);
        
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                Map.of(
                    "answer", answer,
                    "images", images,
                    "comments", comments
                )
            )
 );
    }
    
    @GetMapping("/question/{questionId}")
    public ResponseEntity<ApiResponse> getAnswersByQuestionId(
            @PathVariable Long questionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("accepted").descending().and(Sort.by("voteCount").descending()));
        Page<Answer> answers = answerService.getAnswersByQuestionId(questionId, pageable);
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                answers
                )
            );
    }
    
    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse> getAnswersByUserId(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<Answer> answers = answerService.getAnswersByUserId(userId, pageable);
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                answers
                )
            );
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse> updateAnswer(@PathVariable Long id, @RequestBody AnswerUpdateRequest request) {
        Answer updatedAnswer = answerService.updateAnswer(id, request.getContent());
        if (updatedAnswer == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                updatedAnswer
                )
            );
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse> deleteAnswer(@PathVariable Long id) {
        answerService.deleteAnswer(id);
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                null
                )
            );
    }
    
    @PostMapping("/{id}/vote")
    public ResponseEntity<ApiResponse> voteAnswer(@PathVariable Long id, @RequestBody VoteRequest request) {
        answerService.voteAnswer(id, request.getUserId(), request.getVoteType());
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                null
                )
            );
    }
    
    @PostMapping("/{id}/accept")
    public ResponseEntity<ApiResponse> acceptAnswer(@PathVariable Long id, @RequestBody AcceptRequest request) {
        answerService.acceptAnswer(id, request.getQuestionId());
        return ResponseEntity.ok(
            ApiResponse.success(
                ResponseStatus.SUCCESS.getCode(),
                ResponseStatus.SUCCESS.getMessage(),
                null
                )
            );
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<ApiResponse> likeAnswer(
            @PathVariable("id") Long id,
                        HttpServletRequest request
    ) {
        try {
            String authorizationHeader = request.getHeader("Authorization");
            Long userId = extractUserId(authorizationHeader);

            String message = answerService.voteAnswer(id,userId,true);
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


    // 创建子回答（二级评论或多级评论）
    @PostMapping("/{id}/comments")
    public ResponseEntity<ApiResponse> createAnswerComment(
            @PathVariable("id") Long answerId,
            @RequestBody Map<String, Object> request
    ) {
        try {
            // ========== 核心修复：安全转换 userId 类型 ==========
            // 方案1：兼容 Integer/Long/String 类型的 userId
            Object userIdObj = request.get("userId");
            Long userId = null;
            if (userIdObj instanceof Integer) {
                userId = ((Integer) userIdObj).longValue(); // Integer 转 Long
            } else if (userIdObj instanceof Long) {
                userId = (Long) userIdObj; // 本身是 Long 直接用
            } else if (userIdObj instanceof String) {
                userId = Long.parseLong((String) userIdObj); // 字符串转 Long
            }

            String content = (String) request.get("content");

            // ========== 同步修复 parentCommentId 转换（避免类似问题） ==========
            Object parentCommentIdObj = request.get("parentCommentId");
            Long parentCommentId = null;
            if (parentCommentIdObj != null) {
                if (parentCommentIdObj instanceof Integer) {
                    parentCommentId = ((Integer) parentCommentIdObj).longValue();
                } else if (parentCommentIdObj instanceof Long) {
                    parentCommentId = (Long) parentCommentIdObj;
                } else if (parentCommentIdObj instanceof String) {
                    parentCommentId = Long.parseLong((String) parentCommentIdObj);
                }
            }

            // 参数校验
            if (userId == null || content == null) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        ResponseStatus.BAD_REQUEST.getCode(),
                        "请求数据不完整"
                ));
            }

            AnswerComment comment = answerCommentService.saveComment(answerId, userId, content, parentCommentId);
            return ResponseEntity.ok(ApiResponse.success(
                    ResponseStatus.SUCCESS.getCode(),
                    "子回答创建成功",
                    comment
            ));
        } catch (NumberFormatException e) {
            // 单独捕获数字格式错误
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    "用户ID/父评论ID格式错误，必须是数字"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    "创建失败:" + e.getMessage()
            ));
        }
    }


    
    // 请求体类
    static class AnswerCreateRequest {
        private Long questionId;
        private Long userId;
        private String username;
        private String content;
        private List<String> imageUrls;
        
        // getters and setters
        public Long getQuestionId() { return questionId; }
        public void setQuestionId(Long questionId) { this.questionId = questionId; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public List<String> getImageUrls() { return imageUrls; }
        public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }
    }
    
    static class AnswerUpdateRequest {
        private String content;
        
        // getters and setters
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }
    
    static class VoteRequest {
        private Long userId;
        private Boolean voteType;
        
        // getters and setters
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public Boolean getVoteType() { return voteType; }
        public void setVoteType(Boolean voteType) { this.voteType = voteType; }
    }
    
    static class AcceptRequest {
        private Long questionId;
        
        // getters and setters
        public Long getQuestionId() { return questionId; }
        public void setQuestionId(Long questionId) { this.questionId = questionId; }
    }
    
    static class CommentRequest {
        private Long userId;
        private String username;
        private String content;
        
        // getters and setters
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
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
