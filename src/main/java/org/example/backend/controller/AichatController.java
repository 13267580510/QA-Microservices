package org.example.backend.controller;

import com.auth0.jwt.exceptions.JWTVerificationException;
import dev.langchain4j.data.message.ChatMessageType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.example.backend.dto.AIFileUploadResultDTO;
import org.example.backend.dto.BatchSaveMessagesRequest;
import org.example.backend.dto.ChatMessageDTO;
import org.example.backend.dto.ChatSessionDTO;
import org.example.backend.model.ChatSessionEntity;
import org.example.backend.service.ai.ChatService;
import org.example.backend.service.ai.ChatMessageService;
import org.example.backend.service.ai.OCR.OcrService;
import org.example.backend.service.ai.document.DocumentReaderService;
import org.example.backend.service.ai.fileUpload.AttachmentService;
import org.example.backend.service.ai.memory.HybridChatMemoryStore;
import org.example.backend.service.ai.session.ChatSessionService;
import org.example.backend.service.ai.session.SessionManager;
import org.example.backend.utils.ApiResponse;
import org.example.backend.utils.FileFormatValidator;
import org.example.backend.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.Authentication;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/chat")
public class AichatController {
    @Autowired
    private OcrService ocrService;
    @Autowired
    private ChatService chatService;

    @Autowired
    private SessionManager sessionManager;

    @Autowired
    private HybridChatMemoryStore hybridChatMemoryStore;

    @Autowired
    private ChatSessionService chatSessionService;

    @Autowired
    private ChatMessageService chatMessageService;

    @Autowired
    private AttachmentService attachmentService;
    @Autowired
    private DocumentReaderService documentReaderService;

    /**
     * SSE流式聊天（使用新的混合存储）
     */
    @PostMapping(value = "/sse")
    public Flux<ServerSentEvent<Object>> sseChatWithAttachment(
            HttpServletRequest request, // 注入request用于兼容URL参数
            @RequestParam(value = "memoryId", required = false) String memoryId,
            @RequestParam("message") String message,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        // 新增：兼容URL参数（如果FormData中没有，从request中获取）

        if (memoryId == null) {
            memoryId = request.getParameter("memoryId");
        }
        if (message == null || message.isEmpty()) {
            message = request.getParameter("message");
        }

        // 新增：提前校验message参数
        if (message == null || message.isEmpty()) {
            return Flux.just(
                    ServerSentEvent.<Object>builder()
                            .event("error")
                            .data(ApiResponse.error(400, "message参数不能为空"))
                            .build()
            );
        }
        String tempMemoryId = memoryId;
        String tempMessage = message;
        // 原有逻辑完全不变
        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                throw new SecurityException("未提供有效的认证令牌");
            }

            log.info("开始处理AI对话聊天（带附件）: userId={}, messageLength={}, hasFile={}",
                    userId, tempMessage.length(), file != null && !file.isEmpty());

            String finalMemoryId = sessionManager.getOrCreateSession(tempMemoryId, String.valueOf(userId));
            String extractedText = null;
            String fileName = null;
            String finalMessage = null;

            if (file != null && !file.isEmpty()) {
                if (FileFormatValidator.isImageFile(file)) {
                    System.out.println("接收到的是一个图片");
                    fileName = file.getOriginalFilename();
                    log.info("开始OCR识别附件: filename={}, size={}", fileName, file.getSize());

                    try {
                        extractedText = ocrService.recognizeTextFromImage(file);
                        log.info("附件OCR识别成功: filename={}, 文件内容长度={}", fileName, extractedText.length());
                        finalMessage = buildMessageWithAttachment(tempMessage, "图片包含的文字:" + extractedText, fileName);
                        log.info("构建带附件的消息，总长度: {}", finalMessage.length());

                    } catch (Exception e) {
                        log.error("附件OCR识别失败", e);
                        extractedText = "【附件识别失败，请重试】";
                        finalMessage = buildMessageWithAttachment(tempMessage, extractedText, fileName);
                    }

                } else if (FileFormatValidator.isDocFile(file)) {
                    System.out.println("接收到的是一个文档");
                    fileName = file.getOriginalFilename();
                    try {
                        extractedText = documentReaderService.readDocumentContent(file);
                        finalMessage = buildMessageWithAttachment(tempMessage, "文档内容:" + extractedText, fileName);
                        log.info("文档读取成功: filename={}, 内容长度={}", fileName, extractedText.length());
                    } catch (Exception e) {
                        log.error("文档读取失败", e);
                        extractedText = "【文档读取失败，请重试】";
                        finalMessage = buildMessageWithAttachment(tempMessage, extractedText, fileName);
                    }
                } else {
                    throw new IllegalArgumentException("上传的附件格式不符合要求");
                }
            } else {
                finalMessage = tempMessage;
            }


            chatSessionService.incrementMessageCount(userId, finalMemoryId);

            log.debug("会话信息: sessionId={}, userId={}, hasAttachment={}",
                    finalMemoryId, userId, extractedText != null);

            Map<String, Object> result = new HashMap<>();
            result.put("sessionId", finalMemoryId);
            result.put("userId", userId);
            result.put("finalMessage", finalMessage);
            result.put("hasAttachment", extractedText != null);
            result.put("fileName", fileName);

            return result;

        }).flatMapMany(sessionInfo -> {
            String sessionId = (String) sessionInfo.get("sessionId");
            Long userId = (Long) sessionInfo.get("userId");
            String finalMessage = (String) sessionInfo.get("finalMessage");
            Boolean hasAttachment = (Boolean) sessionInfo.get("hasAttachment");
            String fileName = (String) sessionInfo.get("fileName");

            log.debug("开始流式对话: sessionId={}, messageLength={}, hasAttachment={}",
                    sessionId, finalMessage.length(), hasAttachment);
            System.out.println("用户发来的消息是: " + finalMessage);
            return chatService.sseChat(sessionId, finalMessage)
                    .map(chunk -> {
                        ApiResponse response = ApiResponse.success(200, "处理成功", chunk);
                        return ServerSentEvent.<Object>builder()
                                .event("message")
                                .id(UUID.randomUUID().toString())
                                .data(response)
                                .build();
                    })
                    .concatWithValues(
                            ServerSentEvent.<Object>builder()
                                    .event("complete")
                                    .data(ApiResponse.success(200, "对话完成", Map.of(
                                            "sessionId", sessionId,
                                            "userId", userId,
                                            "expiryTime", LocalDateTime.now().plusHours(24),
                                            "message", "对话流已结束"
                                    )))
                                    .build()
                    )
                    .onErrorResume(e -> {
                        log.error("AI对话处理失败: sessionId={}", sessionId, e);
                        return Flux.just(
                                ServerSentEvent.<Object>builder()
                                        .event("error")
                                        .data(ApiResponse.error(500, "处理失败: " + e.getMessage()))
                                        .build()
                        );
                    });
        }).onErrorResume(e -> {
            // 全局异常处理：给前端更友好的提示
            String errorMsg = e.getMessage();
            if (e instanceof HttpMediaTypeNotSupportedException) {
                errorMsg = "请求格式错误：带文件请用multipart/form-data，不带文件请用FormData或URL参数";
            } else if (e instanceof SecurityException) {
                errorMsg = "认证失败：" + errorMsg;
            } else if (e instanceof IllegalArgumentException) {
                errorMsg = "参数错误：" + errorMsg;
            }

            return Flux.just(
                    ServerSentEvent.<Object>builder()
                            .event("error")
                            .data(ApiResponse.error(500, errorMsg))
                            .build()
            );
        });
    }

    /**
     * 创建新会话（使用新的ChatSessionService）
     */
    @PostMapping("/session/new")
    public Mono<ResponseEntity<ApiResponse>> createNewSession(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader,
            @RequestParam(value = "title", required = false) String title) {

        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error(401, "请提供有效的认证令牌"));
            }

            // 生成会话ID
            String sessionId = "session_" + System.currentTimeMillis() + "_" +
                    UUID.randomUUID().toString().substring(0, 8);

            // 创建新会话（保存到MySQL和Redis）
            ChatSessionEntity session = chatSessionService.saveOrUpdateSession(sessionId, userId, title);

            // 返回响应
            Map<String, Object> data = Map.of(
                    "sessionId", session.getSessionId(),
                    "userId", session.getUserId(),
                    "title", session.getTitle(),
                    "createdAt", session.getCreatedAt(),
                    "expiryTime", session.getExpiryTime()
            );

            return ResponseEntity.ok(
                    ApiResponse.success(200, "新会话创建成功", data)
            );

        }).onErrorResume(e ->
                Mono.just(ResponseEntity
                        .status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(ApiResponse.error(500, "创建新会话失败: " + e.getMessage())))
        );
    }

    /**
     * 结束会话（使用新的服务）
     */
    @DeleteMapping("/session/{sessionId}")
    public Mono<ApiResponse> deleteSession(
            @PathVariable String sessionId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ApiResponse.error(401, "请提供有效的认证令牌");
            }

            // 删除会话（包括MySQL和Redis中的数据）
            chatSessionService.deleteSession(sessionId, userId);

            return ApiResponse.success(200, "会话已删除", Map.of(
                    "sessionId", sessionId,
                    "userId", userId,
                    "deletedAt", LocalDateTime.now()
            ));
        }).onErrorResume(e ->
                Mono.just(ApiResponse.error(500, "删除会话失败: " + e.getMessage()))
        );
    }

    /**
     * 获取会话信息（使用混合存储）
     */
    @GetMapping("/session/{sessionId}/info")
    public Mono<ApiResponse> getSessionInfo(
            @PathVariable String sessionId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ApiResponse.error(401, "请提供有效的认证令牌");
            }

            // 获取会话信息
            ChatSessionEntity session = chatSessionService.getSession(userId,sessionId);
            if (session == null) {
                return ApiResponse.error(404, "会话不存在或已过期");
            }

            // 检查权限
            if (!session.getUserId().equals(userId)) {
                return ApiResponse.error(403, "无权访问此会话");
            }

            // 构建响应数据
            Map<String, Object> data = new HashMap<>();
            data.put("sessionId", session.getSessionId());
            data.put("userId", session.getUserId());
            data.put("title", session.getTitle());
            data.put("createdAt", session.getCreatedAt());
            data.put("lastAccessed", session.getLastAccessed());
            data.put("messageCount", session.getMessageCount());
            data.put("expiryTime", session.getExpiryTime());
            data.put("isActive", session.getIsActive());
            data.put("isValid", session.getIsActive() != null && session.getIsActive()
                    && (session.getExpiryTime() == null || LocalDateTime.now().isBefore(session.getExpiryTime())));

            return ApiResponse.success(200, "获取会话信息成功", data);
        }).onErrorResume(e ->
                Mono.just(ApiResponse.error(500, "获取会话信息失败: " + e.getMessage()))
        );
    }

    @GetMapping("/sessions")
    public Mono<ResponseEntity<ApiResponse>> getUserSessions(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {
        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error(401, "请提供有效的认证令牌"));
            }

            log.debug("获取用户会话列表: userId={}", userId);

            List<ChatSessionEntity> sessions = chatSessionService.getUserSessions(userId);
            //List<ChatSessionEntity> sessions = chatSessionService.getUserSessionsWithoutCache(userId);

            // 诊断缓存问题
            chatSessionService.diagnoseCacheIssue(userId);

            // 转换为DTO列表
            List<ChatSessionDTO> sessionList = sessions.stream()
                    .map(session -> {
                        log.debug("转换会话: sessionId={}, class={}",
                                session.getSessionId(), session.getClass().getName());
                        return convertToSessionDTO(session);
                    })
                    .collect(Collectors.toList());

            // 统计信息
            int total = sessionList.size();
            long validCount = sessionList.stream()
                    .filter(ChatSessionDTO::getIsValid)
                    .count();

            Map<String, Object> data = Map.of(
                    "userId", userId,
                    "total", total,
                    "validCount", validCount,
                    "sessions", sessionList
            );

            return ResponseEntity.ok(
                    ApiResponse.success(200, "获取用户会话列表成功", data)
            );

        }).onErrorResume(e -> {
            log.error("获取用户会话列表失败", e);
            if (e instanceof JWTVerificationException) {
                return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error(401, "认证令牌已过期或无效")));
            }
            return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "获取用户会话列表失败: " + e.getMessage())));
        });
    }

    /**
     * 更新会话标题
     */
    @PutMapping("/session/{sessionId}/title")
    public Mono<ApiResponse> updateSessionTitle(
            @PathVariable String sessionId,
            @RequestBody Map<String, String> requestBody,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ApiResponse.error(401, "请提供有效的认证令牌");
            }

            String title = requestBody.get("title");
            if (title == null || title.trim().isEmpty()) {
                return ApiResponse.error(400, "标题不能为空");
            }

            log.debug("更新会话标题: sessionId={}, userId={}, title={}", sessionId, userId, title);

            // 更新会话标题
            ChatSessionEntity updatedSession = chatSessionService.updateSessionTitle(sessionId, title, userId);

            return ApiResponse.success(200, "会话标题更新成功", Map.of(
                    "sessionId", updatedSession.getSessionId(),
                    "userId", updatedSession.getUserId(),
                    "title", updatedSession.getTitle(),
                    "updatedAt", LocalDateTime.now()
            ));
        }).onErrorResume(e -> {
            if (e instanceof SecurityException) {
                return Mono.just(ApiResponse.error(403, e.getMessage()));
            }
            return Mono.just(ApiResponse.error(500, "更新会话标题失败: " + e.getMessage()));
        });
    }


    @GetMapping("/session/{sessionId}/messages")
    public Mono<ResponseEntity<ApiResponse>> getSessionMessages(
            @PathVariable String sessionId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            // 1. 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error(401, "请提供有效的认证令牌"));
            }

            log.debug("获取会话消息: sessionId={}, userId={}", sessionId, userId);

            // 2. 获取会话信息用于权限验证
            ChatSessionEntity session = chatSessionService.getSession(userId, sessionId);
            if (session == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "会话不存在或已过期"));
            }

            // 3. 检查权限
            if (!session.getUserId().equals(userId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error(403, "无权访问此会话"));
            }

            // 4. 获取原始消息列表（包含SYSTEM）
            List<ChatMessageDTO> allMessages = chatMessageService.getMessagesAsDTO(sessionId);

            // 5. 最终精准过滤+内容截断
            List<ChatMessageDTO> filteredMessages = new ArrayList<>();
            // 定义需要过滤的文件相关特征关键词
            List<String> fileRelatedKeywords = Arrays.asList(
                    "用户上传了文件：",
                    "【文件内容开始】",
                    "【文件内容结束】",
                    "文档内容:",
                    "请基于上述文件内容回答用户的问题。",
                    "用户的问题：",
                    "【"
            );
            for (ChatMessageDTO dto : allMessages) {
                // 第一步：过滤SYSTEM类型消息
                if (dto.getType() != null && "SYSTEM".equals(dto.getType())) {
                    continue;
                }

                String content = dto.getContent();
                if (content == null || content.trim().isEmpty()) {
                    continue;
                }

                // 第二步：核心截断逻辑——只保留RAG提示词之前的内容
                String ragFlag = "Answer using the following information:";

                String cleanContent;
                if (content.contains(ragFlag)) {
                    // 截断到RAG提示词之前，去除换行/空格后判断是否有效
                    cleanContent = content.substring(0, content.indexOf(ragFlag)).trim();
                    // 若截断后为空（纯检索内容），则过滤该消息
                    if (cleanContent.isEmpty()) {
                        continue;
                    }
                } else {
                    // 无RAG提示词，保留原始内容（去除首尾空格）
                    cleanContent = content.trim();
                }

                // 第三步：过滤纯检索特征的内容（兜底）
                if (cleanContent.contains("NORMAL\" \"0\" \"0\" \"0\"")
                        || cleanContent.contains("id\" \"title\" \"user_id\"")
                        || cleanContent.equals("null")) {
                    continue;
                }

                System.out.println("过滤RGA辅助词后的用户消息："+cleanContent);



                // 1. 移除文件上传提示行（比如「用户上传了文件：05Math.md」）
                cleanContent = cleanContent.replaceAll("用户上传了文件：[^\\n]+\\n?", "");
                // 2. 移除文件内容包裹符及中间的所有内容
                cleanContent = cleanContent.replaceAll("【文件内容开始】[\\s\\S]*【文件内容结束】", "");
                // 3. 移除零散的文档内容标识
                for (String keyword : fileRelatedKeywords) {
                    cleanContent = cleanContent.replace(keyword, "");
                }
                // 4. 去除多余的换行和空格，规整格式
                cleanContent = cleanContent.replaceAll("\\n+", "\n").trim();
                // 过滤后内容为空则跳过
                if (cleanContent.isEmpty()) {
                    continue;
                }

                System.out.println("过滤文档消息后的用户消息"+cleanContent);


                // 第四步：更新DTO的cleanContent，加入结果列表
                ChatMessageDTO cleanDto = new ChatMessageDTO();
                // 复制原DTO的所有字段（或用BeanUtils.copyProperties）
                cleanDto.setSessionId(dto.getSessionId());
                cleanDto.setIndex(dto.getIndex());
                cleanDto.setType(dto.getType());
                cleanDto.setRole(dto.getRole());
                cleanDto.setContent(cleanContent);
                cleanDto.setMetadata(dto.getMetadata());
                cleanDto.setTimestamp(dto.getTimestamp());

                filteredMessages.add(cleanDto);
            }

            // 6. 构建响应数据
            Map<String, Object> responseData = new HashMap<>();
            responseData.put("sessionId", sessionId);
            responseData.put("userId", userId);
            responseData.put("title", session.getTitle());
            responseData.put("totalMessages", allMessages.size());
            responseData.put("displayMessagesCount", filteredMessages.size());
            responseData.put("messages", filteredMessages);
            responseData.put("sessionInfo", Map.of(
                    "createdAt", session.getCreatedAt(),
                    "lastAccessed", session.getLastAccessed(),
                    "messageCount", session.getMessageCount()
            ));

            // 7. 返回响应
            return ResponseEntity.ok(
                    ApiResponse.success(200, "获取会话消息成功", responseData)
            );

        }).onErrorResume(e -> {
            log.error("获取会话消息失败", e);
            if (e instanceof JWTVerificationException) {
                return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error(401, "认证令牌已过期或无效")));
            }
            return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "获取会话消息失败: " + e.getMessage())));
        });
    }
    /**
     * 过滤RAG检索辅助内容的核心方法
     * @param content 消息内容
     * @return true=保留（非检索内容），false=过滤（是检索内容）
     */
    private boolean filterRagAuxiliaryContent(String content) {
        if (content == null) {
            return false;
        }
        // 核心过滤规则：
        // 1. 过滤包含RAG检索标识的内容
        if (content.contains("Answer using the following information:")) {
            return false;
        }
        // 2. 过滤包含大量无意义标签/重复内容的检索列表（可根据实际情况扩展关键词）
        String lowerContent = content.toLowerCase();
        if (lowerContent.contains("normal")
                && (lowerContent.contains("vue.js") || lowerContent.contains("react")
                || lowerContent.contains("spring boot") || lowerContent.contains("docker")
                || lowerContent.contains("kubernetes") || lowerContent.contains("linux"))
                && content.contains("null")) {
            return false;
        }
        // 3. 过滤纯数字/乱码/重复符号的无意义内容
        if (content.matches("^[0-9\\s\"',:/]+$") || content.trim().equals("null")) {
            return false;
        }
        // 保留其他有效内容
        return true;
    }
    /**
     * 批量保存消息（用于数据迁移或批量导入）
     */
    @PostMapping("/session/{sessionId}/messages/batch")
    public Mono<ResponseEntity<ApiResponse>> batchSaveMessages(
            @PathVariable String sessionId,
            @RequestBody BatchSaveMessagesRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error(401, "请提供有效的认证令牌"));
            }

            log.debug("批量保存消息: sessionId={}, userId={}, messageCount={}",
                    sessionId, userId, request.getMessages().size());

            // 确保sessionId一致
            request.setSessionId(sessionId);
            request.setUserId(userId);

            // 批量保存消息
            int savedCount = chatMessageService.saveMessages(request);

            return ResponseEntity.ok(
                    ApiResponse.success(200, "批量保存消息成功", Map.of(
                            "sessionId", sessionId,
                            "userId", userId,
                            "savedCount", savedCount,
                            "totalRequested", request.getMessages().size(),
                            "savedAt", LocalDateTime.now()
                    ))
            );

        }).onErrorResume(e -> {
            log.error("批量保存消息失败", e);
            if (e instanceof SecurityException) {
                return Mono.just(ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error(403, e.getMessage())));
            }
            return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "批量保存消息失败: " + e.getMessage())));
        });
    }

    /**
     * 导出会话消息（用于备份）
     */
    @GetMapping("/session/{sessionId}/export")
    public Mono<ResponseEntity<ApiResponse>> exportSessionMessages(
            @PathVariable String sessionId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error(401, "请提供有效的认证令牌"));
            }

            log.debug("导出会话消息: sessionId={}, userId={}", sessionId, userId);

            // 导出消息
            Map<String, Object> exportData = chatMessageService.exportSessionMessages(sessionId, userId);

            return ResponseEntity.ok(
                    ApiResponse.success(200, "导出会话消息成功", exportData)
            );

        }).onErrorResume(e -> {
            log.error("导出会话消息失败", e);
            if (e instanceof SecurityException) {
                return Mono.just(ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error(403, e.getMessage())));
            }
            return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "导出会话消息失败: " + e.getMessage())));
        });
    }

    /**
     * 清理过期会话
     */
    @PostMapping("/sessions/cleanup")
    public Mono<ApiResponse> cleanupExpiredSessions(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);

            int cleanedCount;
            if (userId != null) {
                // 清理指定用户的过期会话
                cleanedCount = chatSessionService.cleanupExpiredSessions();
                log.info("清理用户过期会话: userId={}, count={}", userId, cleanedCount);

                return ApiResponse.success(200, "用户过期会话已清理", Map.of(
                        "userId", userId,
                        "cleanedCount", cleanedCount,
                        "cleanupTime", LocalDateTime.now()
                ));
            } else {
                // 清理所有过期会话
                cleanedCount = chatSessionService.cleanupExpiredSessions();
                log.info("清理所有过期会话: count={}", cleanedCount);

                return ApiResponse.success(200, "所有过期会话已清理", Map.of(
                        "cleanedCount", cleanedCount,
                        "cleanupTime", LocalDateTime.now(),
                        "note", "已清理过期会话，包括数据库和缓存"
                ));
            }
        }).onErrorResume(e ->
                Mono.just(ApiResponse.error(500, "清理会话失败: " + e.getMessage()))
        );
    }

    /**
     * 获取会话统计信息
     */
    @GetMapping("/sessions/stats")
    public Mono<ApiResponse> getSessionStats(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);

            Map<String, Object> data = new HashMap<>();
            data.put("currentTime", LocalDateTime.now());

            if (userId != null) {
                // 获取用户特定统计
                List<ChatSessionEntity> userSessions = chatSessionService.getUserSessions(userId);
                long activeCount = userSessions.stream()
                        .filter(session -> session.getIsActive() != null && session.getIsActive())
                        .filter(session -> session.getExpiryTime() == null ||
                                LocalDateTime.now().isBefore(session.getExpiryTime()))
                        .count();

                data.put("userId", userId);
                data.put("userSessionCount", userSessions.size());
                data.put("userActiveSessionCount", activeCount);
            }

            // 添加系统统计（这里可以添加更多统计信息）
            data.put("systemTime", LocalDateTime.now());
            data.put("note", "统计信息基于数据库查询，缓存用于加速访问");

            return ApiResponse.success(200, "获取会话统计成功", data);
        }).onErrorResume(e ->
                Mono.just(ApiResponse.error(500, "获取会话统计失败: " + e.getMessage()))
        );
    }


    /**
     * 上传图片并OCR识别，然后自动提问
     */
    @PostMapping(value = "/upload-with-query", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ResponseEntity<ApiResponse>> uploadImageAndQuery(
            @RequestParam("sessionId") String sessionId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "question", required = false) String question,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            // 验证和提取用户ID
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error(401, "请提供有效的认证令牌"));
            }

            if (file.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(ApiResponse.error(400, "文件不能为空"));
            }

            // 1. 进行OCR识别
            log.info("开始OCR识别并提问: sessionId={}, filename={}",
                    sessionId, file.getOriginalFilename());

            String recognizedText;
            try {
                recognizedText = ocrService.recognizeTextFromImage(file);
                System.out.println("获得到识别后的文字");
            } catch (Exception e) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ApiResponse.error(400, "OCR识别失败: " + e.getMessage()));
            }

            // 2. 如果提供了问题，则使用AI回答
            String aiResponse = null;
            if (question != null && !question.trim().isEmpty()) {
                String prompt = String.format("基于以下文本内容回答问题：\n\n%s\n\n问题：%s",
                        recognizedText, question);

                try {
                    aiResponse = chatService.chat(prompt);
                } catch (Exception e) {
                    log.error("AI回答失败", e);
                }
            }

            // 3. 返回结果
            Map<String, Object> data = new HashMap<>();
            data.put("sessionId", sessionId);
            data.put("fileName", file.getOriginalFilename());
            data.put("fileSize", file.getSize());
            data.put("recognizedText", recognizedText);
            data.put("textLength", recognizedText.length());
            data.put("question", question);
            data.put("aiResponse", aiResponse);

            return ResponseEntity.ok(
                    ApiResponse.success(200, "文件识别并处理成功", data)
            );

        }).onErrorResume(e -> {
            log.error("文件上传识别失败", e);
            return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "处理失败: " + e.getMessage())));
        });
    }
    /**
     * 获取支持的文件类型
     */
    @GetMapping("/upload/supported-types")
    public Mono<ApiResponse> getSupportedFileTypes(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {

        return Mono.fromCallable(() -> {
            Long userId = extractUserId(authorizationHeader);
            if (userId == null) {
                return ApiResponse.error(401, "请提供有效的认证令牌");
            }

            List<String> supportedTypes = attachmentService.getSupportedFileTypes();

            return ApiResponse.success(200, "获取支持的文件类型成功", Map.of(
                    "supportedTypes", supportedTypes,
                    "maxFileSize", "10MB", // 可以配置化
                    "notes", "支持文本提取和图片OCR"
            ));
        }).onErrorResume(e ->
                Mono.just(ApiResponse.error(500, "获取支持的文件类型失败: " + e.getMessage()))
        );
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
            log.warn("解析JWT令牌失败", e);
            return null;
        }
    }

    /**
     * 转换会话实体为DTO
     */
    private ChatSessionDTO convertToSessionDTO(ChatSessionEntity entity) {
        return ChatSessionDTO.builder()
                .sessionId(entity.getSessionId())
                .title(entity.getTitle())
                .userId(entity.getUserId())
                .createdAt(entity.getCreatedAt())
                .lastAccessed(entity.getLastAccessed())
                .messageCount(entity.getMessageCount())
                .expiryTime(entity.getExpiryTime())
                .isValid(entity.getIsActive() != null && entity.getIsActive()
                        && (entity.getExpiryTime() == null || LocalDateTime.now().isBefore(entity.getExpiryTime())))
                .build();
    }

    /**
     * 构建带附件的消息
     */
    private String buildMessageWithAttachment(String originalMessage, String extractedText, String fileName) {
        // 避免附件文本过长，截取前2000个字符
        String trimmedText = extractedText;
        boolean isTruncated = false;

        if (extractedText.length() > 2000) {
            trimmedText = extractedText.substring(0, 2000);
            isTruncated = true;
        }

        StringBuilder finalMessage = new StringBuilder();

        // 如果有文件，添加文件信息
        if (fileName != null) {
            finalMessage.append("【用户上传了文件：").append(fileName).append("】\n\n");
        }

        // 添加用户原始消息
        if (originalMessage != null && !originalMessage.trim().isEmpty()) {
            finalMessage.append("用户的问题：").append(originalMessage).append("\n\n");
        }

        // 添加附件内容
        finalMessage.append("【文件内容开始】\n");
        finalMessage.append(trimmedText);
        if (isTruncated) {
            finalMessage.append("\n...（文件内容已截断，完整内容请查看附件）");
        }
        finalMessage.append("\n【文件内容结束】\n\n");

        // 添加指令
        if (originalMessage != null && !originalMessage.trim().isEmpty()) {
            finalMessage.append("请基于上述文件内容回答用户的问题。");
        } else {
            finalMessage.append("请总结或分析上述文件内容。");
        }

        return finalMessage.toString();
    }

}