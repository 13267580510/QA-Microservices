package org.example.article.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
public class ImageUploadService {

    @Value("${upload.path}")
    private String uploadPath;

    /**
     * 保存图片（从临时目录移动到目标目录）
     * @param tempFilePath 临时文件的完整访问路径（如：/uploads/temp_cover/xxx.jpg）
     * @param subDirectory 目标子目录（如：cover、article）
     * @return 保存后的文件访问路径
     * @throws IOException 文件操作异常
     */
    public String saveImage(String tempFilePath, String subDirectory) throws IOException {
        System.out.println("=== 保存图片 ===");
        System.out.println("临时文件路径: " + tempFilePath);
        System.out.println("目标子目录: " + subDirectory);

        // 安全检查
        if (tempFilePath == null || tempFilePath.isEmpty()) {
            throw new IllegalArgumentException("临时文件路径不能为空");
        }

        // 使用 Path 来解析路径，避免手动处理字符串
        Path tempPath = Paths.get(tempFilePath);
        String fileName = tempPath.getFileName().toString();
        System.out.println("文件名: " + fileName);

        // 获取父目录名（临时目录）
        Path parentPath = tempPath.getParent();
        if (parentPath == null) {
            throw new IllegalArgumentException("临时文件路径格式不正确，缺少父目录: " + tempFilePath);
        }
        String tempDirName = parentPath.getFileName().toString();
        System.out.println("临时目录名: " + tempDirName);

        // 构建临时文件的绝对路径
        Path tempAbsolutePath = Paths.get(uploadPath, tempDirName, fileName);
        System.out.println("临时文件绝对路径: " + tempAbsolutePath.toAbsolutePath().normalize());

        // 检查临时文件是否存在
        if (!Files.exists(tempAbsolutePath)) {
            System.err.println("临时文件不存在: " + tempAbsolutePath);
            throw new IOException("临时文件 " + tempFilePath + " 不存在。");
        }

        // 构建目标目录的绝对路径
        Path targetDirectory = Paths.get(uploadPath, subDirectory);
        System.out.println("目标目录: " + targetDirectory.toAbsolutePath().normalize());

        // 检查目标目录是否存在，如果不存在则创建
        if (!Files.exists(targetDirectory)) {
            Files.createDirectories(targetDirectory);
            System.out.println("创建目标目录: " + targetDirectory);
        }

        // 构建目标文件的完整路径
        Path targetFilePath = targetDirectory.resolve(fileName);
        System.out.println("目标文件路径: " + targetFilePath.toAbsolutePath().normalize());

        // 移动文件到目标目录
        Files.move(tempAbsolutePath, targetFilePath, StandardCopyOption.REPLACE_EXISTING);
        System.out.println("文件移动成功");

        // 返回新的访问URL
        String newUrl = "/uploads/" + subDirectory + "/" + fileName;
        System.out.println("新访问URL: " + newUrl);

        return newUrl;
    }

    /**
     * 重载方法：兼容旧调用（保持原有逻辑但修复问题）
     */
    public String saveImage(String tempDirectory, String fileName, String subDirectory) throws IOException {
        System.out.println("=== 保存图片（旧方式调用）===");
        System.out.println("tempDirectory: " + tempDirectory);
        System.out.println("fileName: " + fileName);
        System.out.println("subDirectory: " + subDirectory);

        // 构建临时文件的绝对路径
        Path tempAbsolutePath = Paths.get(uploadPath, tempDirectory, fileName);
        System.out.println("临时文件绝对路径: " + tempAbsolutePath.toAbsolutePath().normalize());

        // 检查临时文件是否存在
        if (!Files.exists(tempAbsolutePath)) {
            System.err.println("临时文件不存在: " + tempAbsolutePath);
            throw new IOException("临时文件 " + tempDirectory + "/" + fileName + " 不存在。");
        }

        // 构建目标目录的绝对路径
        Path targetDirectory = Paths.get(uploadPath, subDirectory);
        System.out.println("目标目录: " + targetDirectory.toAbsolutePath().normalize());

        // 检查目标目录是否存在，如果不存在则创建
        if (!Files.exists(targetDirectory)) {
            Files.createDirectories(targetDirectory);
            System.out.println("创建目标目录: " + targetDirectory);
        }

        // 构建目标文件的完整路径
        Path targetFilePath = targetDirectory.resolve(fileName);
        System.out.println("目标文件路径: " + targetFilePath.toAbsolutePath().normalize());

        // 移动文件到目标目录
        Files.move(tempAbsolutePath, targetFilePath, StandardCopyOption.REPLACE_EXISTING);
        System.out.println("文件移动成功");

        // 返回新的访问URL
        String newUrl = "/uploads/" + subDirectory + "/" + fileName;
        System.out.println("新访问URL: " + newUrl);

        return newUrl;
    }
    public String uploadTempImage(MultipartFile file, String subDirectory) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传的文件不能为空");
        }

        System.out.println("=== 上传调试信息 ===");
        System.out.println("uploadPath 配置: " + uploadPath);
        System.out.println("subDirectory: " + subDirectory);

        // 获取当前工作目录
        String workingDir = System.getProperty("user.dir");
        System.out.println("当前工作目录: " + workingDir);

        // 构建完整路径
        Path directory = Paths.get(uploadPath, subDirectory);
        System.out.println("相对路径: " + directory);

        // 获取绝对路径
        Path absoluteDirectory = directory.toAbsolutePath().normalize();
        System.out.println("绝对路径: " + absoluteDirectory);

        if (!Files.exists(directory)) {
            System.out.println("目录不存在，正在创建: " + absoluteDirectory);
            Files.createDirectories(directory);
            System.out.println("目录创建成功");
        } else {
            System.out.println("目录已存在: " + absoluteDirectory);
        }

        // 生成唯一文件名
        String fileName = UUID.randomUUID().toString() + "_" + file.getOriginalFilename();
        Path targetPath = directory.resolve(fileName);
        Path absoluteTargetPath = targetPath.toAbsolutePath().normalize();
        System.out.println("目标文件绝对路径: " + absoluteTargetPath);

        // 保存文件
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
        System.out.println("文件保存成功!");

        // 验证文件是否存在
        if (Files.exists(absoluteTargetPath)) {
            System.out.println("验证: 文件已存在 - " + absoluteTargetPath);
            System.out.println("文件大小: " + Files.size(absoluteTargetPath) + " 字节");
        } else {
            System.out.println("警告: 文件保存后不存在!");
        }

        System.out.println("=== 调试信息结束 ===");

        // 返回访问URL
        return "/uploads/" + subDirectory + "/" + fileName;
    }


    @PostConstruct
    public void showUploadPath() {
        System.out.println("================== 路径信息 ==================");
        System.out.println("配置的 uploadPath: " + uploadPath);

        // 1. 当前工作目录
        String workingDir = System.getProperty("user.dir");
        System.out.println("当前工作目录: " + workingDir);

        // 2. uploadPath 的绝对路径
        Path absoluteUploadPath = Paths.get(uploadPath).toAbsolutePath().normalize();
        System.out.println("uploadPath 绝对路径: " + absoluteUploadPath);

        // 3. 完整的上传目录路径（包括子目录）
        Path tempCoverPath = absoluteUploadPath.resolve("temp_cover");
        System.out.println("temp_cover 完整路径: " + tempCoverPath);

        // 4. 检查目录是否存在
        System.out.println("目录是否存在: " + Files.exists(tempCoverPath));

        System.out.println("================== 路径信息结束 ==================");
    }

}