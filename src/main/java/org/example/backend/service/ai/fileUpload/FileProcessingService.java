package org.example.backend.service.ai.fileUpload;


import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.parser.TextDocumentParser;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import dev.langchain4j.data.document.parser.apache.poi.ApachePoiDocumentParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;

@Slf4j
@Service
public class FileProcessingService {

    private static final List<String> SUPPORTED_TYPES = Arrays.asList(
            "txt", "pdf", "doc", "docx", "jpg", "jpeg", "png", "md"
    );

    private final Path uploadDir = Path.of("uploads");

    public FileProcessingService() throws IOException {
        if (!Files.exists(uploadDir)) {
            Files.createDirectories(uploadDir);
        }
    }

    /**
     * 处理上传的文件
     */
    public String processFile(MultipartFile file) throws IOException {
        String originalFilename = file.getOriginalFilename();
        String fileExtension = getFileExtension(originalFilename);

        if (!isSupportedFileType(fileExtension)) {
            throw new IllegalArgumentException("不支持的文件类型: " + fileExtension);
        }

        // 保存临时文件
        Path tempFile = uploadDir.resolve(System.currentTimeMillis() + "_" + originalFilename);
        file.transferTo(tempFile.toFile());

        try {
            // 根据文件类型选择解析器
            DocumentParser parser = getDocumentParser(fileExtension);
            Document document = FileSystemDocumentLoader.loadDocument(tempFile, parser);

            String extractedText = document.text();

            log.info("文件处理成功: {}, 提取字符数: {}", originalFilename, extractedText.length());

            // 清理临时文件
            Files.deleteIfExists(tempFile);

            return extractedText;

        } catch (Exception e) {
            // 清理临时文件
            Files.deleteIfExists(tempFile);
            throw new RuntimeException("文件解析失败: " + e.getMessage(), e);
        }
    }

    /**
     * 获取文档解析器
     */
    private DocumentParser getDocumentParser(String fileExtension) {
        switch (fileExtension.toLowerCase()) {
            case "pdf":
                return new ApachePdfBoxDocumentParser();
            case "doc":
            case "docx":
                return new ApachePoiDocumentParser();
            case "txt":
            case "md":
            default:
                return new TextDocumentParser();
        }
    }

    /**
     * 检查文件类型是否支持
     */
    public boolean isSupportedFileType(String fileExtension) {
        return SUPPORTED_TYPES.contains(fileExtension.toLowerCase());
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
     * 获取支持的文件类型列表
     */
    public List<String> getSupportedFileTypes() {
        return SUPPORTED_TYPES;
    }
}