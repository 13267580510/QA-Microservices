package org.example.backend.service.ai.document;

import com.alibaba.fastjson2.JSON;
import org.apache.commons.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.pdfbox.Loader;
import org.springframework.mock.web.MockMultipartFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * 文档内容读取服务
 * 支持格式：TXT、DOC、DOCX、PDF、XLS、XLSX、JSON
 * 特性：自动编码适配、大文件兼容、资源自动释放、异常友好提示
 */
@Service // 标记为Spring服务，可直接注入使用
public class DocumentReaderService {
    private static final Logger log = LoggerFactory.getLogger(DocumentReaderService.class);

    // 支持的文件类型（小写）
    private static final Set<String> SUPPORTED_TYPES = new HashSet<>();

    static {
        // 初始化支持的文件类型
        SUPPORTED_TYPES.add("txt");
        SUPPORTED_TYPES.add("doc");
        SUPPORTED_TYPES.add("docx");
        SUPPORTED_TYPES.add("pdf");
        SUPPORTED_TYPES.add("xls");
        SUPPORTED_TYPES.add("xlsx");
        SUPPORTED_TYPES.add("json");
        SUPPORTED_TYPES.add("md");
    }

    /**
     * 核心方法：读取上传文件的内容（统一入口）
     *
     * @param file 上传的文件（MultipartFile）
     * @return 文档纯文本内容
     * @throws DocumentReadException 自定义读取异常
     */
    public String readDocumentContent(MultipartFile file) throws DocumentReadException {
        // 1. 基础校验
        validateFile(file);

        // 2. 获取文件信息
        String fileName = file.getOriginalFilename();
        String suffix = getFileSuffix(fileName);

        // 3. 按类型读取内容
        try {
            return switch (suffix) {
                case "txt" -> readTxt(file);
                case "doc" -> readDoc(file);
                case "docx" -> readDocx(file);
                case "pdf" -> readPdf(file);
                case "xls", "xlsx" -> readExcel(file);
                case "json" -> readJson(file);
                case "md" -> readMd(file);
                default -> throw new DocumentReadException("不支持的文件类型：" + suffix);
            };
        } catch (Exception e) {
            log.error("读取文档[{}]失败", fileName, e);
            throw new DocumentReadException("读取文件失败：" + e.getMessage(), e);
        }
    }

    /**
     * 扩展方法：读取本地文件内容
     *
     * @param filePath 本地文件路径
     * @return 文档纯文本内容
     * @throws DocumentReadException 自定义读取异常
     */
    public String readLocalDocumentContent(String filePath) throws DocumentReadException {
        File file = new File(filePath);
        if (!file.exists()) {
            throw new DocumentReadException("本地文件不存在：" + filePath);
        }
        if (!file.isFile()) {
            throw new DocumentReadException("路径不是文件：" + filePath);
        }

        try (FileInputStream fis = new FileInputStream(file)) {
            // 转换为MultipartFile（复用上传文件的读取逻辑）
            MultipartFile multipartFile = new MockMultipartFile(
                    file.getName(), file.getName(), null, fis
            );
            return readDocumentContent(multipartFile);
        } catch (Exception e) {
            log.error("读取本地文件[{}]失败", filePath, e);
            throw new DocumentReadException("读取本地文件失败：" + e.getMessage(), e);
        }
    }

    // ------------------- 私有工具方法 -------------------

    /**
     * 校验文件合法性
     */
    private void validateFile(MultipartFile file) throws DocumentReadException {
        if (file.isEmpty()) {
            throw new DocumentReadException("上传的文件为空");
        }
        if (file.getOriginalFilename() == null) {
            throw new DocumentReadException("文件名不能为空");
        }
        String suffix = getFileSuffix(file.getOriginalFilename());
        if (!SUPPORTED_TYPES.contains(suffix)) {
            throw new DocumentReadException("不支持的文件类型：" + suffix + "，支持类型：" + SUPPORTED_TYPES);
        }
        // 可选：文件大小限制（例如限制100MB）
        long maxSize = 100 * 1024 * 1024;
        if (file.getSize() > maxSize) {
            throw new DocumentReadException("文件大小超过限制（最大支持100MB）");
        }
    }

    /**
     * 获取文件后缀（小写）
     */
    private String getFileSuffix(String fileName) throws DocumentReadException {
        int lastDotIndex = fileName.lastIndexOf(".");
        if (lastDotIndex == -1 || lastDotIndex == fileName.length() - 1) {
            throw new DocumentReadException("文件没有后缀名：" + fileName);
        }
        return fileName.substring(lastDotIndex + 1).toLowerCase();
    }

    // ------------------- 各类型文件读取实现 -------------------

    /**
     * 新增：读取Markdown文件（保留原始格式，自动适配编码）
     * Markdown本质是文本文件，读取逻辑类似TXT但优化了编码适配
     */
    private String readMd(MultipartFile file) throws IOException {
        InputStream is = file.getInputStream();
        // Markdown文件常见编码：UTF-8 > UTF-8-BOM > GBK > GB2312
        try {
            // 优先尝试UTF-8
            return IOUtils.toString(is, StandardCharsets.UTF_8).trim();
        } catch (Exception e1) {
            is.reset();
            try {
                // 尝试UTF-8-BOM（Windows下常见）
                return IOUtils.toString(is, "UTF-8-BOM").trim();
            } catch (Exception e2) {
                is.reset();
                try {
                    // 尝试GBK
                    return IOUtils.toString(is, "GBK").trim();
                } catch (Exception e3) {
                    is.reset();
                    // 最后尝试GB2312
                    return IOUtils.toString(is, "GB2312").trim();
                }
            }
        }
    }

    /**
     * 读取TXT文件（自动适配UTF-8/GBK编码）
     */
    private String readTxt(MultipartFile file) throws IOException {
        InputStream is = file.getInputStream();
        // 优先UTF-8，失败则尝试GBK
        try {
            return IOUtils.toString(is, StandardCharsets.UTF_8);
        } catch (Exception e) {
            is.reset(); // 重置流指针
            return IOUtils.toString(is, "GBK");
        }
    }

    /**
     * 读取DOC格式Word文件
     */
    private String readDoc(MultipartFile file) throws IOException {
        try (InputStream is = file.getInputStream();
             HWPFDocument doc = new HWPFDocument(is);
             WordExtractor extractor = new WordExtractor(doc)) {
            return extractor.getText().trim();
        }
    }

    /**
     * 读取DOCX格式Word文件
     */
    private String readDocx(MultipartFile file) throws IOException {
        try (InputStream is = file.getInputStream();
             XWPFDocument docx = new XWPFDocument(is);
             XWPFWordExtractor extractor = new XWPFWordExtractor(docx)) {
            return extractor.getText().trim();
        }
    }

    /**
     * 读取PDF文件（支持解密、多页合并）
     */
    private String readPdf(MultipartFile file) throws IOException {
        try (InputStream is = file.getInputStream();
             PDDocument pdfDoc = Loader.loadPDF(is.readAllBytes())) {
            // 移除PDF加密（如果有）
            if (pdfDoc.isEncrypted()) {
                pdfDoc.setAllSecurityToBeRemoved(true);
            }
            PDFTextStripper stripper = new PDFTextStripper();
            // 提取所有页面内容
            stripper.setStartPage(1);
            stripper.setEndPage(pdfDoc.getNumberOfPages());
            return stripper.getText(pdfDoc).trim();
        }
    }

    /**
     * 读取Excel文件（XLS/XLSX），合并所有单元格内容
     */
    private String readExcel(MultipartFile file) throws IOException {
        try (InputStream is = file.getInputStream();
             Workbook workbook = WorkbookFactory.create(is)) {
            StringBuilder sb = new StringBuilder();

            // 遍历所有工作表
            for (Sheet sheet : workbook) {
                sb.append("【工作表：").append(sheet.getSheetName()).append("】\n");

                // 遍历所有行（跳过空行）
                for (Row row : sheet) {
                    if (isRowEmpty(row)) {
                        continue;
                    }
                    // 遍历所有单元格
                    for (Cell cell : row) {
                        sb.append(getCellValue(cell)).append("\t");
                    }
                    sb.append("\n");
                }
                sb.append("\n");
            }
            return sb.toString().trim();
        }
    }

    /**
     * 读取JSON文件（格式化输出，便于阅读）
     */
    private String readJson(MultipartFile file) throws IOException {
        String jsonStr = IOUtils.toString(file.getInputStream(), StandardCharsets.UTF_8);
        // 格式化JSON（FastJSON2）
        return JSON.toJSONString(jsonStr);
    }

    /**
     * 获取Excel单元格值（统一转换为字符串）
     */
    private String getCellValue(Cell cell) {
        if (cell == null) {
            return "";
        }
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> {
                // 处理数字/日期类型
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getDateCellValue().toString();
                } else {
                    // 避免科学计数法
                    yield String.valueOf(cell.getNumericCellValue());
                }
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> cell.getCellFormula();
            default -> "";
        };
    }

    /**
     * 判断Excel行是否为空
     */
    private boolean isRowEmpty(Row row) {
        if (row == null) {
            return true;
        }
        for (int c = row.getFirstCellNum(); c < row.getLastCellNum(); c++) {
            Cell cell = row.getCell(c);
            if (cell != null && cell.getCellType() != CellType.BLANK && !getCellValue(cell).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    // ------------------- 自定义异常 -------------------

    /**
     * 文档读取自定义异常（便于业务层捕获和处理）
     */
    public static class DocumentReadException extends Exception {
        public DocumentReadException(String message) {
            super(message);
        }

        public DocumentReadException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}