package org.example.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
// 修正前缀：yml里是aliyun: 开头，不是ocr.aliyun（原前缀会导致读取不到配置）
@ConfigurationProperties(prefix = "aliyun")
public class AliyunOcrConfig {
    // 1. 移除硬编码的默认值（避免覆盖yml配置，让yml里的配置生效）
    // 2. 字段名和yml中的配置名自动映射（Spring支持短横线<->驼峰转换，如access-key-id ↔ accessKeyId）
    private String accessKeyId;
    private String accessKeySecret;
    private String endpoint;
    private String regionId;

    // 不同类型的OCR服务（默认值通过字段初始化设置，而非硬编码写死）
    private boolean enableGeneral = true;      // 通用文字识别
    private boolean enableTable = true;        // 表格识别
    private boolean enableDoc = true;          // 文档识别
    private boolean enableInvoice = true;      // 票据识别
    private boolean enableIdCard = true;       // 身份证识别
    private boolean enableBusinessLicense = true; // 营业执照识别

    // 高级功能配置
    private boolean enableLayoutAnalysis = true; // 版面分析
    private int timeout = 5000;                // 超时时间(毫秒)
    private int retryCount = 3;                // 重试次数
}