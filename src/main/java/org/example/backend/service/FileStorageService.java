package org.example.backend.service;

import io.micrometer.common.util.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FilenameUtils;
import org.example.backend.config.FileStorageConfig;
import org.example.backend.config.FileUploadConfig;
import org.example.backend.dto.*;
import org.example.backend.model.FileChunkRecord;
import org.example.backend.model.FileInfo;
import org.example.backend.model.ResourceCategory; // 新增：资源分类实体类
import org.example.backend.model.User;
import org.example.backend.repository.FileChunkRecordRepository;
import org.example.backend.repository.FileInfoRepository;
import org.example.backend.repository.ResourceCategoryRepository; // 新增：资源分类Repository
import org.example.backend.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {
    private final FileUploadConfig config;
    private final FileInfoRepository fileRepository;
    private final FileChunkRecordRepository chunkRecordRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    // 新增：注入分类Repository
    private final ResourceCategoryRepository categoryRepository;
    private final FileStorageConfig storageConfig;  // 文件存储配置
    private final FileUploadConfig uploadConfig;    // 上传配置



    @Value("${upload.temp.dir:/temp/uploads}")
    private String tempDir;

    @Value("${file.storage.path}")
    private String finalDir;

    @Value("${upload.chunk.size:104857600}") // 100MB
    private long defaultChunkSize;

    /**
     * 从数据库查询所有分类（按创建时间降序）
     * @return 分类名称列表
     */
    public List<String> getValidCategories() {
        return categoryRepository.findAllByOrderByCreateTimeDesc()
                .stream()
                .map(ResourceCategory::getCategoryName)
                .collect(Collectors.toList());
    }

    /**
     * 验证分类是否有效（根据数据库中是否存在该分类名称）
     * @param category 分类名称
     * @return 有效返回true，无效抛出异常
     */
    private boolean validateCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            throw new IllegalArgumentException("分类名称不能为空");
        }
        boolean exists = categoryRepository.existsByCategoryName(category);
        if (!exists) {
            throw new IllegalArgumentException("无效的文件分类：" + category);
        }
        return true;
    }


    /**
     * 根据文件ID获取文件路径
     */
    public Path getFilePathById(Long fileId) throws IOException {
        FileInfo fileInfo = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("文件不存在"));

        if (fileInfo.getFilePath() == null || fileInfo.getFilePath().isEmpty()) {
            throw new RuntimeException("文件路径为空");
        }

        // 使用文件存储根目录（不是上传目录！）
        Path basePath = storageConfig.getRootPath();

        // 处理相对路径
        String relativePath = fileInfo.getFilePath();
        if (relativePath.startsWith("/")) {
            relativePath = relativePath.substring(1);
        }

        String baseName = FilenameUtils.getBaseName(fileInfo.getFileName());
        String extension = FilenameUtils.getExtension(fileInfo.getFileName());
        String timestamp = String.valueOf(System.currentTimeMillis());

        // 拼接完整路径
        Path filePath = basePath.resolve(relativePath).normalize();

        log.info("文件查找详情:");
        log.info("  文件ID: {}", fileId);
        log.info("  文件名: {}", fileInfo.getFileName());
        log.info("  数据库相对路径: {}", fileInfo.getFilePath());
        log.info("  存储根目录: {}", basePath.toAbsolutePath());
        log.info("  完整路径: {}", filePath.toAbsolutePath());

        // 验证文件是否存在
        if (!Files.exists(filePath)) {
            // 详细错误信息
            log.error("文件不存在!");
            log.error("  检查的路径: {}", filePath.toAbsolutePath());
            log.error("  路径是否存在: {}", Files.exists(filePath));

            // 列出目录内容
            Path parentDir = filePath.getParent();
            if (Files.exists(parentDir)) {
                try (Stream<Path> files = Files.list(parentDir)) {
                    log.info("  目录 {} 包含的文件:", parentDir);
                    files.forEach(f -> log.info("    - {}", f.getFileName()));
                } catch (IOException e) {
                    log.error("  无法列出目录内容: {}", e.getMessage());
                }
            } else {
                log.error("  父目录不存在: {}", parentDir);
            }

            throw new RuntimeException("文件在存储系统中不存在: " + filePath.toAbsolutePath());
        }

        if (!Files.isReadable(filePath)) {
            throw new RuntimeException("文件不可读");
        }

        log.info("文件验证成功，大小: {} bytes", Files.size(filePath));
        return filePath;
    }



    /**
     * 检查分片是否存在
     */
    public boolean checkChunkExists(Long fileId, int chunkIndex) {
        String chunkKey = getChunkKey(fileId, chunkIndex);
        return Files.exists(getChunkPath(fileId, chunkIndex));
    }



    /**
     * 获取分页文件列表
     */
    public Page<FileInfoDTO> getFilePage(String category, Pageable pageable) {
        Page<FileInfo> filePage;
        System.out.println("category:"+category);
        if (!Objects.equals(category, "all") && !category.trim().isEmpty()) {
            // 优化：校验分类有效性
            validateCategory(category);
            filePage = fileRepository.findByCategory(category, pageable);
        } else {
            filePage = fileRepository.findAll(pageable);
        }

        return filePage.map(this::convertToDTO);
    }

    /**
     * 搜索文件（USER和ADMIN都可以访问）
     */
    public List<FileInfoDTO> searchFiles(String keyword) {
        List<FileInfo> files = fileRepository.searchFiles(keyword);
        return files.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取文件详情（USER和ADMIN都可以访问）
     */
    public FileInfoDTO getFileDetail(Long fileId) {
        FileInfo fileInfo = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("文件不存在"));
        return convertToDTO(fileInfo);
    }

    /**
     * 下载文件（USER和ADMIN都可以访问）
     */
    public Path downloadFile(Long fileId) {
        FileInfo fileInfo = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("文件不存在"));


        Path filePath = Paths.get(fileInfo.getFilePath());
        if (!Files.exists(filePath)) {
            throw new RuntimeException("文件不存在");
        }

        return filePath;
    }

    /**
     * 获取所有分类（USER和ADMIN都可以访问）
     * 兼容原有接口，返回分类名称列表
     */
    public List<String> getCategories() {
        return getValidCategories();
    }
//==========================文件上传 API===================================================
    /**
     * 检查文件状态
     */
    public FileCheckResult checkFile(FileCheckRequest request) {
        FileCheckResult result = new FileCheckResult();

        // 1. 检查是否已存在相同MD5的完整文件
        Optional<FileInfo> existingFileOpt = fileRepository
                .findByMd5AndFileNameAndFileSizeAndCompleted(
                        request.getMd5(),
                        request.getFileName(),
                        request.getFileSize()
                );
        System.out.println("检查文件是否存在");
        if (existingFileOpt.isPresent()) {
            System.out.println("文件已经存在，跳过上传");
            FileInfo existingFile = existingFileOpt.get();
            result.setExist(true);
            result.setFileId(existingFile.getId());
            result.setSkipUpload(true);
            return result;
        }
        System.out.println("检查文件是否处于未上传完");
        // 2. 检查是否有未完成的文件上传记录
        List<FileInfo> unfinishedFiles = fileRepository
                .findUnfinishedByMd5(request.getMd5());

        if (!unfinishedFiles.isEmpty()) {
            System.out.println("是未上传完文件");
            // 取第一个未完成的文件（理论上应该只有一个）
            FileInfo unfinishedFile = unfinishedFiles.get(0);
            List<Integer> uploadedIndexes = chunkRecordRepository
                    .findChunkIndexesByFileId(unfinishedFile.getId());

            result.setExist(true);
            result.setFileId(unfinishedFile.getId());
            result.setUploadedChunks(uploadedIndexes);
            result.setTotalChunks(unfinishedFile.getChunkCount());
            result.setFilePath(unfinishedFile.getFilePath());
            result.setChunkSize(defaultChunkSize);
            result.setUploadStatus(0);

            return result;
        }
        System.out.println("是新文件，准备创建文件记录");
        // 3. 新文件，创建文件记录
        FileInfo newFile = createFileInfo(request);
        fileRepository.save(newFile);

        result.setFileId(newFile.getId());
        result.setTotalChunks(calculateTotalChunks(request.getFileSize()));
        result.setChunkSize(defaultChunkSize);
        result.setFilePath(newFile.getFilePath());
        result.setUploadStatus(0);
        System.out.println("检查完成，返回检查结果:"+ result);
        return result;
    }

    /**
     * 上传文件切片
     */
    @Transactional(rollbackFor = Exception.class)
    public void uploadChunk(ChunkUploadRequest request,MultipartFile chunk) throws IOException {
        // 验证文件是否存在
        FileInfo fileInfo = fileRepository.findById(request.getFileId())
                .orElseThrow(() -> new RuntimeException("文件记录不存在"));

        // 检查切片是否已上传（幂等性）
        Optional<FileChunkRecord> existingChunkOpt = chunkRecordRepository
                .findByFileIdAndChunkIndex(request.getFileId(), request.getChunkIndex());

        if (existingChunkOpt.isPresent()) {
            log.info("分片已上传，跳过: fileId={}, chunkIndex={}",
                    request.getFileId(), request.getChunkIndex());
            return;
        }

        // 生成切片哈希
        String chunkHash = calculateChunkHash(chunk);

        // 验证切片哈希（可选）
        if (request.getChunkHash() != null && !chunkHash.equals(request.getChunkHash())) {
            throw new RuntimeException("切片哈希校验失败");
        }

        // 生成唯一文件名并保存切片
        String uniqueFileName = generateUniqueFileName(
                fileInfo.getFileName(),
                request.getChunkIndex()
        );

        Path chunkPath = saveChunkFile(chunk, uniqueFileName);

        // 保存切片记录
        FileChunkRecord record = FileChunkRecord.builder()
                .fileId(request.getFileId())
                .chunkIndex(request.getChunkIndex())
                .chunkHash(chunkHash)
                .chunkSize(chunk.getSize())
                .chunkPath(chunkPath.toString())
                .uploadIp(request.getClientIp())
                .build();

        chunkRecordRepository.save(record);

        // 更新已上传切片数
        fileRepository.incrementUploadedChunks(request.getFileId());

        // 更新上传状态为"上传中"
        if (fileInfo.getUploadStatus() == 0) {
            fileRepository.updateUploadStatus(request.getFileId(), 1);
        }
    }

    /**
     * 合并所有切片
     */
    @Transactional(rollbackFor = Exception.class)
    public FileInfo mergeChunks(Long fileId) throws IOException {
        FileInfo fileInfo = fileRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("文件记录不存在"));

        // 获取所有切片记录
        List<FileChunkRecord> chunks = chunkRecordRepository.findByFileId(fileId);

        if (chunks.size() != fileInfo.getChunkCount()) {
            throw new RuntimeException("切片数量不完整");
        }

        // 按索引排序
        chunks.sort(Comparator.comparingInt(FileChunkRecord::getChunkIndex));

        // 合并文件
        Path finalPath = mergeAllChunks(fileInfo, chunks);

        // 更新文件信息
        fileInfo.setFileSize(Files.size(finalPath));
        fileInfo.setUploadStatus(2); // 完成状态
        fileInfo.setUploadedChunks(fileInfo.getChunkCount());
        fileRepository.save(fileInfo);

        // 清理临时切片文件
        cleanupTempChunks(chunks);

        // 可选：删除切片记录或保留（用于审计）
        // chunkRecordRepository.deleteByFileId(fileId);

        return fileInfo;
    }

    /**
     * 创建文件记录
     */
    private FileInfo createFileInfo(FileCheckRequest request) {
        int totalChunks = calculateTotalChunks(request.getFileSize());

        return FileInfo.builder()
                .fileName(request.getFileName())
                .fileSize(request.getFileSize())
                .md5(request.getMd5())
                .userId(request.getUserId())
                .uploadIp(request.getClientIp())
                .uploadStatus(0)
                .chunkCount(totalChunks)
                .uploadedChunks(0)
                .category(request.getCategory())
                .createTime(LocalDateTime.now())
                .filePath(getFilePath(request.getCategory())+request.getFileName())
                .build();
    }

    /**
     * 计算总分片数
     */
    private int calculateTotalChunks(long fileSize) {
        return (int) Math.ceil((double) fileSize / defaultChunkSize);
    }
    /**
     * 根据文件分类映射存储路径
     */
    private String getFilePath(String catagory) {
        switch (catagory) {
            case "学习资料":
                return "/docs/";
            case "开发工具":
                return "/devtools/";
            case "实用脚本":
                return "/scripts/";
            case "运维工具":
                return "/tools/";
            case "操作系统":
                return "/os/";
            case "办公软件":
                return "/softwares/";
           default:
               return "null";
        }
    }
    /**
     * 保存切片文件
     */
    private Path saveChunkFile(MultipartFile chunk, String fileName) throws IOException {
        Path dirPath = Paths.get(tempDir);
        if (!Files.exists(dirPath)) {
            Files.createDirectories(dirPath);
        }

        Path filePath = dirPath.resolve(fileName);
        chunk.transferTo(filePath.toFile());
        return filePath;
    }

    /**
     * 合并所有切片
     */
    private Path mergeAllChunks(FileInfo fileInfo, List<FileChunkRecord> chunks)
            throws IOException {

        Path finalPath = Paths.get(finalDir,getFilePath(fileInfo.getCategory()), fileInfo.getFileName());


        Files.createDirectories(finalPath.getParent());

        try (BufferedOutputStream bos = new BufferedOutputStream(
                Files.newOutputStream(finalPath, StandardOpenOption.CREATE))) {

            for (FileChunkRecord chunk : chunks) {
                Path chunkPath = Paths.get(chunk.getChunkPath());
                if (!Files.exists(chunkPath)) {
                    throw new RuntimeException("切片文件不存在: " + chunkPath);
                }

                try (BufferedInputStream bis = new BufferedInputStream(
                        Files.newInputStream(chunkPath))) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = bis.read(buffer)) != -1) {
                        bos.write(buffer, 0, bytesRead);
                    }
                }
            }
        }

        return finalPath;
    }

    /**
     * 生成唯一文件名
     */
    private String generateUniqueFileName(String originalName, int chunkIndex) {
        String baseName = FilenameUtils.getBaseName(originalName);
        String extension = FilenameUtils.getExtension(originalName);
        String timestamp = String.valueOf(System.currentTimeMillis());
        String random = UUID.randomUUID().toString().substring(0, 8);

        return String.format("%s_%s_%s_%d.tmp", baseName, timestamp, random, chunkIndex);
    }



    /**
     * 计算切片哈希
     */
    private String calculateChunkHash(MultipartFile chunk) throws IOException {
        try (InputStream is = chunk.getInputStream()) {
            return DigestUtils.md5DigestAsHex(is);
        }
    }

    /**
     * 清理临时切片文件
     */
    private void cleanupTempChunks(List<FileChunkRecord> chunks) {
        for (FileChunkRecord chunk : chunks) {
            try {
                Files.deleteIfExists(Paths.get(chunk.getChunkPath()));
            } catch (IOException e) {
                log.warn("删除临时文件失败: {}", chunk.getChunkPath(), e);
            }
        }
    }

    /**
     * 删除文件（包括物理文件）
     */
    public boolean deleteFile(Long fileId) {
        try {

            // 1. 查询文件信息，获取文件路径
            FileInfo fileInfo = fileRepository.findById(fileId)
                    .orElseThrow(() -> new RuntimeException("文件不存在，ID: " + fileId));

            // 2. 删除数据库记录
            fileRepository.deleteById(fileId);

            // 3. 删除物理文件（如果有的话）
            Path finalPath = Paths.get(finalDir,fileInfo.getFilePath());
            System.out.println("执行删除文件任务，路径为："+finalPath);
            deletePhysicalFile(String.valueOf(finalPath));

            log.info("文件删除成功，ID: {}, 文件名: {}", fileId, fileInfo.getFileName());
            return true;
        } catch (Exception e) {
            log.error("删除文件失败，ID: {}", fileId, e);
            return false;
        }
    }

    /**
     * 删除物理文件
     */
    private void deletePhysicalFile(String filePath) {
        if (StringUtils.isNotBlank(filePath)) {
            try {
                Path path = Paths.get(filePath);
                Files.deleteIfExists(path);
                log.info("物理文件删除成功: {}", filePath);
            } catch (IOException e) {
                log.warn("删除物理文件失败: {}", filePath, e);
                // 注意：这里只记录警告，不抛出异常，因为数据库记录已删除
            }
        }
    }


    /**
     * 修改文件分类（仅更新category字段）
     * @param fileId 文件ID
     * @param newCategory 新分类名称
     * @return 是否修改成功
     */
    public boolean updateFileCategory(Long fileId, String newCategory) {
        // 1. 查询文件是否存在
        Optional<FileInfo> fileInfoOptional = fileRepository.findById(fileId);
        if (fileInfoOptional.isEmpty()) {
            log.warn("修改文件分类失败：文件不存在，fileId={}", fileId);
            return false;
        }

        // 2. 仅更新category字段（核心：其他字段保持不变）
        FileInfo fileInfo = fileInfoOptional.get();
        fileInfo.setCategory(newCategory); // 只修改分类

        // 3. 保存修改
        try {
            fileRepository.save(fileInfo);
            log.info("文件分类修改成功：fileId={}, 原分类={}, 新分类={}",
                    fileId, fileInfo.getCategory(), newCategory);
            return true;
        } catch (Exception e) {
            log.error("保存文件分类修改失败：fileId={}", fileId, e);
            return false;
        }
    }


    // ========== 辅助方法 ==========

    private FileInfoDTO convertToDTO(FileInfo fileInfo) {
        FileInfoDTO dto = new FileInfoDTO();
        dto.setId(fileInfo.getId());
        dto.setFileName(fileInfo.getFileName());
        dto.setFilePath(fileInfo.getFilePath());
        dto.setCategory(fileInfo.getCategory());
        dto.setFileSize(fileInfo.getFileSize());
        dto.setUserId(fileInfo.getUserId());
        dto.setCreateTime(fileInfo.getCreateTime());
        return dto;
    }

    private void saveChunkFile(MultipartFile chunk, Long fileId, int chunkIndex) throws IOException {
        Path chunkPath = getChunkPath(fileId, chunkIndex);
        Files.createDirectories(chunkPath.getParent());

        try (InputStream inputStream = chunk.getInputStream();
             OutputStream outputStream = Files.newOutputStream(chunkPath)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
        }
    }

    private Path getChunkPath(Long fileId, int chunkIndex) {
        return config.getChunkTempPath().resolve(String.valueOf(fileId)).resolve(chunkIndex + ".chunk");
    }

    private String getChunkKey(Long fileId, int chunkIndex) {
        return fileId + "_" + chunkIndex;
    }

    /**
     * 获取文件在存储系统中的目标路径（用于合并后存储）
     */
    private Path getTargetFilePath(String category, String fileName, Long fileId) {
        // 安全文件名
        String safeFileName = fileId + "_" + fileName.replaceAll("[^a-zA-Z0-9._-]", "_");

        // 使用存储目录，不是上传目录
        Path targetPath = storageConfig.getRootPath()
                .resolve(category)
                .resolve(safeFileName);

        // 确保目录存在
        try {
            Files.createDirectories(targetPath.getParent());
        } catch (IOException e) {
            throw new RuntimeException("创建存储目录失败: " + e.getMessage());
        }

        return targetPath;
    }

    private String generateFileKey() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private String getFileType(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex > 0 ? fileName.substring(dotIndex + 1) : "unknown";
    }

    private String calculateFileMd5(Path filePath) throws IOException {
        try (InputStream inputStream = Files.newInputStream(filePath)) {
            return DigestUtils.md5DigestAsHex(inputStream);
        }
    }

    private void initChunkStatus(String fileKey, int chunkCount) {
        String redisKey = "upload:chunk:" + fileKey;
        Map<String, Boolean> status = new HashMap<>();
        for (int i = 0; i < chunkCount; i++) {
            status.put(String.valueOf(i), false);
        }
        redisTemplate.opsForValue().set(redisKey, status, 24, TimeUnit.HOURS);
    }

    private void updateChunkStatus(String fileKey, int chunkIndex) {
        String redisKey = "upload:chunk:" + fileKey;
        @SuppressWarnings("unchecked")
        Map<String, Boolean> status = (Map<String, Boolean>) redisTemplate.opsForValue().get(redisKey);
        if (status != null) {
            status.put(String.valueOf(chunkIndex), true);
            redisTemplate.opsForValue().set(redisKey, status, 24, TimeUnit.HOURS);
        } else {
            throw new RuntimeException("分片状态初始化失败");
        }
    }

    private Map<Integer, Boolean> getChunkStatus(Long fileId) {
        String redisKey = "upload:chunk:" + fileId;
        @SuppressWarnings("unchecked")
        Map<String, Boolean> status = (Map<String, Boolean>) redisTemplate.opsForValue().get(redisKey);
        Map<Integer, Boolean> result = new HashMap<>();
        if (status != null) {
            status.forEach((k, v) -> result.put(Integer.parseInt(k), v));
        }
        return result;
    }

    private boolean checkAllChunksUploaded(Long fileId, int totalChunks) {
        Map<Integer, Boolean> status = getChunkStatus(fileId);
        if (status.size() != totalChunks) {
            return false;
        }
        return status.values().stream().allMatch(Boolean::booleanValue);
    }

    private void cleanUpChunkStatus(Long fileId) {
        String redisKey = "upload:chunk:" + fileId;
        redisTemplate.delete(redisKey);
    }

    private boolean acquireUploadLock(String fileKey) {
        String lockKey = "upload:lock:" + fileKey;
        Long count = redisTemplate.opsForValue().increment(lockKey);
        if (count == 1) {
            redisTemplate.expire(lockKey, 10, TimeUnit.MINUTES);
        }
        return count != null && count <= config.getMaxConcurrent();
    }

    private void releaseUploadLock(String fileKey) {
        String lockKey = "upload:lock:" + fileKey;
        redisTemplate.opsForValue().decrement(lockKey);
    }

    private void cleanupChunkFiles(String fileKey) {
        try {
            Path chunkDir = config.getChunkTempPath().resolve(fileKey);
            if (Files.exists(chunkDir)) {
                Files.walk(chunkDir)
                        .sorted((a, b) -> -a.compareTo(b))
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (IOException e) {
                                log.warn("删除分片文件失败: {}", path, e);
                            }
                        });
            }
        } catch (Exception e) {
            log.error("清理分片文件失败: {}", fileKey, e);
        }
    }


}