package org.example.ai.service.OCR;


import com.aliyun.ocr_api20210707.models.*;
import com.aliyun.ocr_api20210707.Client;
import com.aliyun.tea.TeaException;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teaopenapi.models.OpenApiRequest;
import com.aliyun.teaopenapi.models.Params;
import com.aliyun.teautil.models.RuntimeOptions;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.util.EntityUtils;
import org.example.ai.config.AliyunOcrConfig;
import org.example.ai.utils.gateway.extractAllWords;
import org.example.ai.utils.gateway.util.HttpUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.example.ai.utils.gateway.HttpClient;
import org.example.ai.utils.*;
@Slf4j
@Service
public class AliyunOcrService {

    @Autowired
    private AliyunOcrConfig aliyunOcrConfig;

    // 使用源码中的通用Client
    private Client client;
    private final Map<String, String> ocrCache = new ConcurrentHashMap<>();

    // OCR API固定参数（阿里云20210707版本）
    private static final String OCR_API_VERSION = "2021-07-07";
    private static final String OCR_PROTOCOL = "HTTPS";
    private static final String OCR_METHOD = "POST";
    private static final String OCR_AUTH_TYPE = "AK";
    private static final String OCR_STYLE = "ROA";
    private static final String OCR_BODY_TYPE = "json";
    private static final String OCR_REQ_BODY_TYPE = "stream";

    // 各场景OCR动作名
    private static final String OCR_ACTION_ALL_TEXT = "RecognizeAllText"; // 文档全文字识别
    private static final String OCR_ACTION_CAR_NUMBER = "RecognizeCarNumber"; // 车牌识别
    private static final String OCR_ACTION_GENERAL = "RecognizeGeneral";
    private static final String OCR_ACTION_ADVANCED = "RecognizeAdvanced";
    private static final String OCR_ACTION_DOCUMENT = "RecognizeDocument"; // 文档识别
    private static final String OCR_ACTION_IDCARD = "RecognizeIdcard"; // 身份证识别
    private static final String OCR_ACTION_LICENSE_PLATE = "RecognizeLicensePlate"; // 车牌识别
    private static final String OCR_ACTION_BANK_CARD = "RecognizeBankCard"; // 银行卡识别

    @PostConstruct
    public void init() {
        try {


            // 1. 从配置类中读取参数
            String accessKeyId = aliyunOcrConfig.getAccessKeyId();
            String accessKeySecret = aliyunOcrConfig.getAccessKeySecret();
            String endpoint = aliyunOcrConfig.getEndpoint();
            int timeout = aliyunOcrConfig.getTimeout();

            // 打印配置加载日志
            log.info("阿里云OCR配置加载完成：accessKeyId={}, endpoint={}, timeout={}",
                    accessKeyId, endpoint, timeout);

            // 2. 初始化Config
            Config config = new Config();
            config.setAccessKeyId(accessKeyId);
            config.setAccessKeySecret(accessKeySecret);
            config.setEndpoint(endpoint);
            config.setProtocol(OCR_PROTOCOL);
            config.setMethod(OCR_METHOD);
            config.setReadTimeout(30000);
            config.setConnectTimeout(timeout);

            // 3. 创建Client实例
            this.client = new Client(config);
            log.info("阿里云OCR客户端初始化成功，endpoint: {}", endpoint);
        } catch (Exception e) {
            log.error("阿里云OCR客户端初始化失败", e);
            throw new RuntimeException("OCR服务初始化失败", e);
        }
    }
    public String recognizeGeneral(MultipartFile file) throws Exception {
        String HOST = "https://gjbsb.market.alicloudapi.com";
        String PATH = "/ocrservice/advanced";
        String method = "POST";
        String appcode = "16f11e5e525e413ea6f4e243e7a744d9";
        log.info("开始阿里云OCR通用文字识别: {}", file.getOriginalFilename());

        // 1. 读取文件并转换为Base64编码
        byte[] fileBytes = file.getBytes();
        String imgBase64 = Base64.getEncoder().encodeToString(fileBytes);

        // 2. 构建请求头
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "APPCODE " + appcode);
        headers.put("Content-Type", "application/json; charset=UTF-8");
        Map<String, String> querys = new HashMap<>();

        // 3. 构建请求体
        String bodys = String.format(
                "{\"img\":\"%s\",\"url\":\"\",\"prob\":false,\"charInfo\":false,\"rotate\":false,\"table\":false}",
                imgBase64
        );

        try {
            // 4. 调用API获取响应
            HttpResponse response = HttpUtils.doPost(HOST, PATH, method, headers, querys, bodys);
            String responseJson = EntityUtils.toString(response.getEntity());
            log.info("OCR原始响应：{}", responseJson);

            // 5. 解析JSON提取所有word（适配FastJSON2）
            String allWordsText =  extractAllWords.extractAllWordsAsText(responseJson);
            // 如需返回列表，解开下面注释：
            // List<String> allWordsList = extractAllWordsAsList(responseJson);
            System.out.println("解析allWordsText得到"+allWordsText);
            return allWordsText;
        } catch (Exception e) {
            log.error("OCR识别失败", e);
            return null;
        }
    }



    // ------------------- 文档识别 -------------------
    public String recognizeDocument(MultipartFile file) throws Exception {
        log.info("开始阿里云OCR文档全文字识别: {}", file.getOriginalFilename());

        byte[] fileBytes = readFileBytes(file);
        InputStream inputStream = new ByteArrayInputStream(fileBytes);

        try {
            // 关键修改：替换builder()为无参构造+setBody
            RecognizeAllTextRequest ocrRequest = new RecognizeAllTextRequest();
            ocrRequest.setBody(inputStream);

            // 调用对应动作的API
            Map<String, ?> responseMap = callOcrApi(OCR_ACTION_ALL_TEXT, ocrRequest.getBody());

            // 解析响应
            if (responseMap != null && 200 == (Integer) responseMap.get("statusCode")) {
                Map<String, Object> body = (Map<String, Object>) responseMap.get("body");
                Map<String, Object> data = (Map<String, Object>) body.get("Data");
                return data != null ? (String) data.get("Content") : "";
            } else {
                int statusCode = responseMap != null ? (Integer) responseMap.get("statusCode") : -1;
                throw new RuntimeException("文档OCR识别失败，状态码: " + statusCode);
            }
        } catch (TeaException e) {
            log.error("文档OCR识别失败，错误码：{}，错误信息：{}", e.getCode(), e.getMessage());
            throw new RuntimeException("文档OCR识别失败: " + e.getMessage(), e);
        }
    }

    // ------------------- 身份证识别 -------------------
    public Map<String, String> recognizeIdCard(MultipartFile file, String side) throws Exception {
        log.info("开始阿里云OCR身份证识别: {}，期望面别：{}（自动识别）", file.getOriginalFilename(), side);

        byte[] fileBytes = readFileBytes(file);
        InputStream inputStream = new ByteArrayInputStream(fileBytes);

        try {
            // 关键修改：替换builder()为无参构造+setter
            RecognizeIdcardRequest ocrRequest = new RecognizeIdcardRequest();
            ocrRequest.setBody(inputStream);
            ocrRequest.setOutputQualityInfo(true); // 输出质量信息

            // 提取Query参数
            Map<String, String> queryParams = new HashMap<>();

            // 调用身份证识别API
            Map<String, ?> responseMap = callOcrApi(OCR_ACTION_IDCARD, ocrRequest.getBody(), queryParams);

            // 解析身份证数据
            Map<String, String> idCardData = new HashMap<>();
            if (responseMap != null && 200 == (Integer) responseMap.get("statusCode")) {
                Map<String, Object> body = (Map<String, Object>) responseMap.get("body");
                Map<String, Object> data = (Map<String, Object>) body.get("Data");

                if (data != null) {
                    idCardData.put("识别面别", data.containsKey("Name") ? "正面" : "反面");
                    idCardData.put("姓名", (String) data.getOrDefault("Name", ""));
                    idCardData.put("性别", (String) data.getOrDefault("Sex", ""));
                    idCardData.put("民族", (String) data.getOrDefault("Nation", ""));
                    idCardData.put("出生日期", (String) data.getOrDefault("Birth", ""));
                    idCardData.put("住址", (String) data.getOrDefault("Address", ""));
                    idCardData.put("身份证号", (String) data.getOrDefault("IdNum", ""));
                    idCardData.put("签发机关", (String) data.getOrDefault("Issue", ""));
                    idCardData.put("有效期开始", (String) data.getOrDefault("StartDate", ""));
                    idCardData.put("有效期结束", (String) data.getOrDefault("EndDate", ""));
                }
                return idCardData;
            } else {
                int statusCode = responseMap != null ? (Integer) responseMap.get("statusCode") : -1;
                throw new RuntimeException("身份证OCR识别失败，状态码: " + statusCode);
            }
        } catch (TeaException e) {
            log.error("身份证OCR识别失败，错误码：{}，错误信息：{}", e.getCode(), e.getMessage());
            throw new RuntimeException("身份证OCR识别失败: " + e.getMessage(), e);
        }
    }

    // ------------------- 车牌识别 -------------------
    public String recognizeLicensePlate(MultipartFile file) throws Exception {
        log.info("开始阿里云OCR车牌识别: {}", file.getOriginalFilename());

        byte[] fileBytes = readFileBytes(file);
        InputStream inputStream = new ByteArrayInputStream(fileBytes);

        try {
            // 关键修改：替换builder()为无参构造+setBody
            RecognizeCarNumberRequest ocrRequest = new RecognizeCarNumberRequest();
            ocrRequest.setBody(inputStream);

            // 调用对应动作的API
            Map<String, ?> responseMap = callOcrApi(OCR_ACTION_CAR_NUMBER, ocrRequest.getBody());

            // 解析响应
            if (responseMap != null && 200 == (Integer) responseMap.get("statusCode")) {
                Map<String, Object> body = (Map<String, Object>) responseMap.get("body");
                Map<String, Object> data = (Map<String, Object>) body.get("Data");

                if (data != null && data.containsKey("Number")) {
                    return "车牌号码：" + data.get("Number");
                } else {
                    return "未识别到车牌信息";
                }
            } else {
                int statusCode = responseMap != null ? (Integer) responseMap.get("statusCode") : -1;
                throw new RuntimeException("车牌OCR识别失败，状态码: " + statusCode);
            }
        } catch (TeaException e) {
            log.error("车牌OCR识别失败，错误码：{}，错误信息：{}", e.getCode(), e.getMessage());
            throw new RuntimeException("车牌OCR识别失败: " + e.getMessage(), e);
        }
    }

    // ------------------- 银行卡识别 -------------------
    public Map<String, String> recognizeBankCard(MultipartFile file) throws Exception {
        log.info("开始阿里云OCR银行卡识别: {}", file.getOriginalFilename());

        byte[] fileBytes = readFileBytes(file);
        InputStream inputStream = new ByteArrayInputStream(fileBytes);

        try {
            // 关键修改：替换builder()为无参构造+setBody
            RecognizeBankCardRequest ocrRequest = new RecognizeBankCardRequest();
            ocrRequest.setBody(inputStream);

            // 调用银行卡识别API
            Map<String, ?> responseMap = callOcrApi(OCR_ACTION_BANK_CARD, ocrRequest.getBody());

            // 解析银行卡数据
            Map<String, String> bankCardData = new HashMap<>();
            if (responseMap != null && 200 == (Integer) responseMap.get("statusCode")) {
                Map<String, Object> body = (Map<String, Object>) responseMap.get("body");
                Map<String, Object> data = (Map<String, Object>) body.get("Data");

                if (data != null) {
                    bankCardData.put("卡号", (String) data.get("CardNo"));
                    bankCardData.put("银行名称", (String) data.get("BankName"));
                    bankCardData.put("卡类型", (String) data.get("CardType"));
                }
                return bankCardData;
            } else {
                int statusCode = responseMap != null ? (Integer) responseMap.get("statusCode") : -1;
                throw new RuntimeException("银行卡OCR识别失败，状态码: " + statusCode);
            }
        } catch (TeaException e) {
            log.error("银行卡OCR识别失败，错误码：{}，错误信息：{}", e.getCode(), e.getMessage());
            throw new RuntimeException("银行卡OCR识别失败: " + e.getMessage(), e);
        }
    }

    // ------------------- 高级OCR识别 -------------------
    public Map<String, Object> recognizeAdvanced(MultipartFile file, Map<String, Object> options) throws Exception {
        log.info("开始阿里云OCR高级识别: {}", file.getOriginalFilename());

        byte[] fileBytes = readFileBytes(file);
        InputStream inputStream = new ByteArrayInputStream(fileBytes);

        try {
            // 关键修改：替换builder()为无参构造+setter
            RecognizeAdvancedRequest ocrRequest = new RecognizeAdvancedRequest();
            ocrRequest.setBody(inputStream);

            // 设置可选参数
            if (options != null) {
                if (options.containsKey("outputCharInfo")) {
                    ocrRequest.setOutputCharInfo((Boolean) options.get("outputCharInfo"));
                }
                if (options.containsKey("outputTable")) {
                    ocrRequest.setOutputTable((Boolean) options.get("outputTable"));
                }
                if (options.containsKey("needRotate")) {
                    ocrRequest.setNeedRotate((Boolean) options.get("needRotate"));
                }
            }

            Map<String, ?> responseMap = callOcrApi(OCR_ACTION_ADVANCED, ocrRequest.getBody());

            // 解析响应
            if (responseMap != null && 200 == (Integer) responseMap.get("statusCode")) {
                Map<String, Object> body = (Map<String, Object>) responseMap.get("body");
                return parseAdvancedResponse(body.get("Data"));
            } else {
                int statusCode = responseMap != null ? (Integer) responseMap.get("statusCode") : -1;
                throw new RuntimeException("高级OCR识别失败，状态码: " + statusCode);
            }
        } catch (TeaException e) {
            log.error("高级OCR识别失败，错误码：{}，错误信息：{}", e.getCode(), e.getMessage());
            throw new RuntimeException("高级OCR识别失败: " + e.getMessage(), e);
        }
    }

    // ------------------- 通用API调用封装 -------------------
    private Map<String, ?> callOcrApi(String action, InputStream body) throws Exception {
        return callOcrApi(action, body, new HashMap<>());
    }

    private Map<String, ?> callOcrApi(String action, InputStream body, Map<String, String> query) throws Exception {
        // 1. 构建OpenApiRequest
        OpenApiRequest openApiRequest = new OpenApiRequest();
        openApiRequest.setBody(body);
        openApiRequest.setQuery(query);
        openApiRequest.setHeaders(new HashMap<>());

        // 2. 构建Params参数
        Params params = buildParams(action);

        // 3. 构建运行时选项
        RuntimeOptions runtime = new RuntimeOptions();
        runtime.autoretry = true;
        runtime.maxAttempts = 3;

        // 4. 调用核心API
        return client.callApi(params, openApiRequest, runtime);
    }

    // ------------------- 私有工具方法 -------------------
    private Params buildParams(String action) {
        Params params = new Params();
        params.setAction(action);
        params.setVersion(OCR_API_VERSION);
        params.setProtocol(OCR_PROTOCOL);
        params.setMethod(OCR_METHOD);
        params.setAuthType(OCR_AUTH_TYPE);
        params.setStyle(OCR_STYLE);
        params.setBodyType(OCR_BODY_TYPE);
        params.setReqBodyType(OCR_REQ_BODY_TYPE);
        params.setPathname("/");
        return params;
    }

    private String extractTextFromResponse(Object data) {
        if (data == null) return "";

        try {
            Map<String, Object> dataMap = (Map<String, Object>) data;
            StringBuilder textBuilder = new StringBuilder();

            if (dataMap.containsKey("Content")) {
                textBuilder.append(dataMap.get("Content")).append("\n");
            }

            if (dataMap.containsKey("Prism_WordsInfo")) {
                List<Map<String, Object>> wordsList = (List<Map<String, Object>>) dataMap.get("Prism_WordsInfo");
                for (Map<String, Object> wordObj : wordsList) {
                    if (wordObj.containsKey("Word")) {
                        textBuilder.append(wordObj.get("Word")).append(" ");
                    }
                }
            }

            return textBuilder.toString().trim();
        } catch (Exception e) {
            log.warn("解析OCR响应失败，使用原始数据", e);
            return data.toString();
        }
    }

    private Map<String, Object> parseAdvancedResponse(Object data) {
        Map<String, Object> result = new HashMap<>();
        if (data == null) return result;

        try {
            Map<String, Object> dataMap = (Map<String, Object>) data;
            if (dataMap.containsKey("Content")) result.put("content", dataMap.get("Content"));
            if (dataMap.containsKey("Prism_WordsInfo")) result.put("wordsInfo", dataMap.get("Prism_WordsInfo"));
            if (dataMap.containsKey("Prism_TablesInfo")) result.put("tablesInfo", dataMap.get("Prism_TablesInfo"));
            return result;
        } catch (Exception e) {
            log.error("解析高级响应失败", e);
            throw new RuntimeException("解析OCR响应失败", e);
        }
    }

    private byte[] readFileBytes(MultipartFile file) throws Exception {
        try (InputStream inputStream = file.getInputStream();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
            return outputStream.toByteArray();
        }
    }

    // ------------------- 公共工具方法 -------------------
    public boolean isAvailable() {
        return client != null;
    }

    public boolean testConnection() {
        try {
            OpenApiRequest testRequest = new OpenApiRequest();
            testRequest.setBody(new ByteArrayInputStream(new byte[0]));
            testRequest.setQuery(new HashMap<>());
            testRequest.setHeaders(new HashMap<>());

            Params params = buildParams(OCR_ACTION_GENERAL);
            RuntimeOptions runtime = new RuntimeOptions();
            runtime.autoretry = true;
            runtime.maxAttempts = 3; // 修正：原代码错误写为3000，改为3

            client.callApi(params, testRequest, runtime);
            return true;
        } catch (Exception e) {
            log.warn("OCR服务连接测试失败", e);
            return false;
        }
    }


}