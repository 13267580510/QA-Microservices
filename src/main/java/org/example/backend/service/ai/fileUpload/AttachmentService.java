package org.example.backend.service.ai.fileUpload;


import lombok.extern.slf4j.Slf4j;
import org.example.backend.dto.AIFileUploadResultDTO;
import org.example.backend.service.ai.ChatService;
import org.example.backend.service.ai.OCR.OcrService;
import org.example.backend.service.ai.session.ChatSessionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Slf4j
@Service
public class AttachmentService {

    @Autowired
    private FileProcessingService fileProcessingService;

    @Autowired
    private OcrService ocrService;

    @Autowired
    private ChatService chatService;

    @Autowired
    private ChatSessionService chatSessionService;

    /**
     * 处理文件上传
     */
    public AIFileUploadResultDTO uploadAndProcessFile(String sessionId, MultipartFile file, String description) {
        String originalFilename = file.getOriginalFilename();
        String fileExtension = getFileExtension(originalFilename);

        log.info("开始处理文件上传: sessionId={}, filename={}, size={}",
                sessionId, originalFilename, file.getSize());

        AIFileUploadResultDTO.AIFileUploadResultDTOBuilder resultBuilder = AIFileUploadResultDTO.builder()
                .sessionId(sessionId)
                .fileName(originalFilename)
                .fileType(fileExtension)
                .fileSize(file.getSize())
                .uploadTime(LocalDateTime.now());

        try {
            String extractedText;

            // 根据文件类型选择处理方式
            if (isImageFile(fileExtension)) {
                // 图片文件使用OCR
                extractedText = ocrService.recognizeTextFromImage(file);
            } else {
                // 文档文件使用文档解析
                extractedText = fileProcessingService.processFile(file);
            }

            // 可选：生成摘要
            String summary = generateSummary(extractedText);

            resultBuilder
                    .extractedText(extractedText)
                    .summary(summary)
                    .success(true);

            log.info("文件处理成功: sessionId={}, filename={}, textLength={}",
                    sessionId, originalFilename, extractedText.length());

        } catch (Exception e) {
            log.error("文件处理失败: sessionId={}, filename={}", sessionId, originalFilename, e);
            resultBuilder
                    .success(false)
                    .errorMessage(e.getMessage());
        }

        return resultBuilder.build();
    }

    /**
     * 生成文本摘要
     */
    private String generateSummary(String text) {
        if (text == null || text.length() < 100) {
            return text; // 短文本直接返回
        }

        try {
            // 使用AI生成摘要
            String prompt = "请为以下文本生成一个简短的摘要（100字以内）：\n" +
                    text.substring(0, Math.min(text.length(), 2000));
            return chatService.chat(prompt);
        } catch (Exception e) {
            log.warn("生成摘要失败", e);
            // 返回前200个字符作为简单摘要
            return text.substring(0, Math.min(text.length(), 200)) + "...";
        }
    }

    /**
     * 检查是否是图片文件
     */
    private boolean isImageFile(String fileExtension) {
        List<String> imageExtensions = Arrays.asList("jpg", "jpeg", "png", "gif", "bmp");
        return imageExtensions.contains(fileExtension.toLowerCase());
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
    }

    /**
     * 获取支持的文件类型
     */
    public List<String> getSupportedFileTypes() {
        List<String> types = fileProcessingService.getSupportedFileTypes();
        // 如果OCR启用，添加图片类型
        types.addAll(Arrays.asList("jpg", "jpeg", "png", "gif", "bmp"));
        return types;
    }
}