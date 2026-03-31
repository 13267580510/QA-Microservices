package org.example.ai.utils.gateway;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.Base64;
public class extractAllWords {
    /**
     * 【FastJSON2适配】提取所有word并拼接成连续文本
     * @param responseJson OCR返回的JSON字符串
     * @return 拼接后的纯文本
     */
    public static String extractAllWordsAsText(String responseJson) {
        // FastJSON2解析JSON对象（核心适配：使用com.alibaba.fastjson2.JSONObject）
        JSONObject rootObj = JSONObject.parse(responseJson);
        // 获取prism_wordsInfo数组（FastJSON2兼容getString/getJSONArray方法）
        JSONArray wordsInfoArray = rootObj.getJSONArray("prism_wordsInfo");

        StringBuilder sb = new StringBuilder();
        if (wordsInfoArray != null && !wordsInfoArray.isEmpty()) {
            for (int i = 0; i < wordsInfoArray.size(); i++) {
                // 遍历数组，提取每个word字段
                JSONObject wordObj = wordsInfoArray.getJSONObject(i);
                String word = wordObj.getString("word");
                if (word != null && !word.trim().isEmpty()) {
                    sb.append(word).append(" "); // 每个词加空格分隔
                }
            }
        }
        // 去除末尾多余空格，返回纯文本
        return sb.toString().trim();
    }

    /**
     * 【FastJSON2适配】提取所有word到List<String>
     * @param responseJson OCR返回的JSON字符串
     * @return 所有word的列表
     */
    public static List<String> extractAllWordsAsList(String responseJson) {
        JSONObject rootObj = JSONObject.parse(responseJson);
        JSONArray wordsInfoArray = rootObj.getJSONArray("prism_wordsInfo");

        List<String> wordList = new ArrayList<>();
        if (wordsInfoArray != null && !wordsInfoArray.isEmpty()) {
            for (int i = 0; i < wordsInfoArray.size(); i++) {
                JSONObject wordObj = wordsInfoArray.getJSONObject(i);
                String word = wordObj.getString("word");
                if (word != null && !word.trim().isEmpty()) {
                    wordList.add(word);
                }
            }
        }
        return wordList;
    }
}
