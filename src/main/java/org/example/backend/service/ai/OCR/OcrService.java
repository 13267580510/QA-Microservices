package org.example.backend.service.ai.OCR;


import lombok.extern.slf4j.Slf4j;
import org.example.backend.service.ai.OCR.AliyunOcrService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Slf4j
@Service
public class OcrService {

    @Value("${ocr.enabled:false}")
    private boolean ocrEnabled;

    @Value("${ocr.service:}")
    private String ocrService;

    @Autowired(required = false)
    private AliyunOcrService aliyunOcrService;

    /**
     * 智能识别图片中的文字（自动选择最佳OCR服务）
     */
    public String recognizeTextFromImage(MultipartFile imageFile) throws Exception {
        if (!ocrEnabled) {
            throw new IllegalStateException("OCR功能未启用");
        }

        log.info("开始OCR识别: filename={}, size={}, service={}",
                imageFile.getOriginalFilename(), imageFile.getSize(), ocrService);

        try {
            switch (ocrService.toLowerCase()) {
                case "aliyun":
                    return recognizeWithAliyun(imageFile);
                case "tesseract":
                    return recognizeWithTesseract(imageFile);
                case "baidu":
                    return recognizeWithBaiduOcr(imageFile);
                case "tencent":
                    return recognizeWithTencentOcr(imageFile);
                default:
                    // 默认使用阿里云OCR
                    return recognizeWithAliyun(imageFile);
            }
        } catch (Exception e) {
            log.error("OCR识别失败，尝试备用方案", e);
            // 备用方案：尝试Tesseract
            if (!ocrService.equalsIgnoreCase("tesseract")) {
                try {
                    return recognizeWithTesseract(imageFile);
                } catch (Exception ex) {
                    log.error("备用OCR也失败", ex);
                    throw new RuntimeException("OCR识别失败: " + e.getMessage());
                }
            }
            throw e;
        }
    }

    /**
     * 使用阿里云OCR识别
     */
    private String recognizeWithAliyun(MultipartFile imageFile) throws Exception {
        if (aliyunOcrService == null) {
            throw new IllegalStateException("阿里云OCR服务未配置");
        }

        // 根据文件类型选择合适的OCR服务
        String filename = imageFile.getOriginalFilename();
        if (filename == null) {
            return aliyunOcrService.recognizeGeneral(imageFile);
        }

        // 根据文件后缀选择OCR类型
        String ext = filename.toLowerCase();
        if (ext.endsWith(".pdf") || ext.endsWith(".doc") || ext.endsWith(".docx")) {
            return aliyunOcrService.recognizeDocument(imageFile);
        } else if (isIdCardImage(filename)) {
            // 身份证识别
            Map<String, String> idCardData = aliyunOcrService.recognizeIdCard(imageFile, "face");
            return formatIdCardData(idCardData);
        } else if (isLicensePlateImage(filename)) {
            // 车牌识别
            return aliyunOcrService.recognizeLicensePlate(imageFile);
        } else if (isBankCardImage(filename)) {
            // 银行卡识别
            Map<String, String> bankCardData = aliyunOcrService.recognizeBankCard(imageFile);
            return formatBankCardData(bankCardData);
        } else {
            // 通用识别
            return aliyunOcrService.recognizeGeneral(imageFile);
        }
    }

    /**
     * 判断是否是身份证图片
     */
    private boolean isIdCardImage(String filename) {
        if (filename == null) return false;
        String lowerName = filename.toLowerCase();
        return lowerName.contains("id") || lowerName.contains("身份证") ||
                lowerName.contains("card") || lowerName.contains("sfz");
    }

    /**
     * 判断是否是车牌图片
     */
    private boolean isLicensePlateImage(String filename) {
        if (filename == null) return false;
        String lowerName = filename.toLowerCase();
        return lowerName.contains("plate") || lowerName.contains("车牌") ||
                lowerName.contains("car") || lowerName.contains("车");
    }

    /**
     * 判断是否是银行卡图片
     */
    private boolean isBankCardImage(String filename) {
        if (filename == null) return false;
        String lowerName = filename.toLowerCase();
        return lowerName.contains("bank") || lowerName.contains("银行卡") ||
                lowerName.contains("credit") || lowerName.contains("信用卡");
    }

    /**
     * 格式化身份证数据
     */
    private String formatIdCardData(Map<String, String> idCardData) {
        if (idCardData == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("身份证信息:\n");
        idCardData.forEach((key, value) -> {
            sb.append(key).append(": ").append(value).append("\n");
        });
        return sb.toString();
    }

    /**
     * 格式化银行卡数据
     */
    private String formatBankCardData(Map<String, String> bankCardData) {
        if (bankCardData == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("银行卡信息:\n");
        bankCardData.forEach((key, value) -> {
            sb.append(key).append(": ").append(value).append("\n");
        });
        return sb.toString();
    }

    // 其他OCR服务方法保持不变...
    private String recognizeWithTesseract(MultipartFile imageFile) {
        // Tesseract实现
        throw new UnsupportedOperationException("Tesseract OCR暂未实现");
    }

    private String recognizeWithBaiduOcr(MultipartFile imageFile) {
        throw new UnsupportedOperationException("百度OCR暂未实现");
    }

    private String recognizeWithTencentOcr(MultipartFile imageFile) {
        throw new UnsupportedOperationException("腾讯OCR暂未实现");
    }
}