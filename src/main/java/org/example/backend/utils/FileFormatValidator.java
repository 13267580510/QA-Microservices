package org.example.backend.utils;
import org.springframework.web.multipart.MultipartFile;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * MultipartFile 文件格式判断工具类
 */
public class FileFormatValidator {

    // 定义允许的图片格式（可根据业务需求扩展）
    private static final Set<String> ALLOWED_IMAGE_EXTENSIONS = new HashSet<>(
            Arrays.asList("jpg", "jpeg", "png", "gif", "bmp")
    );

    // 定义允许的文档格式
    private static final Set<String> ALLOWED_DOC_EXTENSIONS = new HashSet<>(
            Arrays.asList("doc", "docx", "pdf", "txt", "xls", "xlsx","md")
    );

    /**
     * 获取文件后缀名（小写）
     * @param file 上传的文件
     * @return 小写的文件后缀，无后缀返回空字符串
     */
    public static String getFileExtension(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return "";
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.contains(".")) {
            return "";
        }

        // 提取最后一个点后的部分作为后缀，并转为小写
        return originalFilename.substring(originalFilename.lastIndexOf(".") + 1).toLowerCase();
    }

    /**
     * 判断文件是否为允许的图片格式
     * @param file 上传的文件
     * @return true-是允许的图片格式，false-不是
     */
    public static boolean isImageFile(MultipartFile file) {
        String extension = getFileExtension(file);
        return !extension.isEmpty() && ALLOWED_IMAGE_EXTENSIONS.contains(extension);
    }

    /**
     * 判断文件是否为允许的文档格式
     * @param file 上传的文件
     * @return true-是允许的文档格式，false-不是
     */
    public static boolean isDocFile(MultipartFile file) {
        String extension = getFileExtension(file);
        return !extension.isEmpty() && ALLOWED_DOC_EXTENSIONS.contains(extension);
    }

    /**
     * 通用方法：判断文件是否为指定格式
     * @param file 上传的文件
     * @param allowedExtensions 允许的文件后缀列表
     * @return true-符合，false-不符合
     */
    public static boolean isAllowedFile(MultipartFile file, Set<String> allowedExtensions) {
        if (file == null || file.isEmpty() || allowedExtensions == null || allowedExtensions.isEmpty()) {
            return false;
        }
        String extension = getFileExtension(file);
        return allowedExtensions.contains(extension);
    }
}