package org.example.backend.controller;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.catalina.connector.ClientAbortException;
import org.example.backend.dto.*;
import org.example.backend.model.FileInfo;
import org.example.backend.service.FileStorageService;
import org.example.backend.utils.ApiResponse;
import org.example.backend.utils.IpUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.example.backend.model.ResponseStatus;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileStorageService;
    private final HttpServletRequest request;

    /**
     * 公共接口：获取所有分类
     */
    @GetMapping("/categories")
    public ResponseEntity<ApiResponse> getCategories() {
        try {
            List<String> categories = fileStorageService.getCategories();
            return ResponseEntity.ok(
                    ApiResponse.success(
                            ResponseStatus.SUCCESS.getCode(),
                            ResponseStatus.SUCCESS.getMessage(),
                            categories
                    )
                    );
        } catch (Exception e) {
            log.error("获取分类失败", e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(
                            ResponseStatus.BAD_REQUEST.getCode(),
                            e.getMessage()
                    )
            );
        }
    }

    /**
     * 公共接口：获取文件列表（可分页、可按分类筛选）
     */
    @GetMapping("/list")
    public ResponseEntity<ApiResponse> getFileList(
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            @RequestParam(value = "sort", defaultValue = "createTime") String sort,
            @RequestParam(value = "order", defaultValue = "desc") String order) {

        try {
            System.out.println("接收到获取文件列表的请求");
            System.out.println("req.category: " + category);
            System.out.println("req.page: " + page);
            System.out.println("req.size: " + size);
            System.out.println("req.sort: " + sort);
            System.out.println("req.order: " + order);
            Sort.Direction direction = "desc".equalsIgnoreCase(order) ? Sort.Direction.DESC : Sort.Direction.ASC;
            Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sort));
            Page<FileInfoDTO> filePage = fileStorageService.getFilePage(category, pageable);
            Map<String, Object> response = new HashMap<>();
            response.put("content", filePage.getContent());
            response.put("totalElements", filePage.getTotalElements());
            response.put("totalPages", filePage.getTotalPages());
            response.put("pageNumber", filePage.getNumber());
            response.put("pageSize", filePage.getSize());
            return ResponseEntity.ok(
                    ApiResponse.success(
                            ResponseStatus.SUCCESS.getCode(),
                            ResponseStatus.SUCCESS.getMessage(),
                            response
                    )
            );
        } catch (Exception e) {
            log.error("获取文件列表失败", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }

    /**
     * 公共接口：搜索文件
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse> searchFiles(@RequestParam("keyword") String keyword) {
        try {
            List<FileInfoDTO> files = fileStorageService.searchFiles(keyword);
//            return ResponseEntity.ok(successResponse("搜索成功", files));
            return ResponseEntity.ok(
                    ApiResponse.success(
                            ResponseStatus.SUCCESS.getCode(),
                            ResponseStatus.SUCCESS.getMessage(),
                            files
                    )
            );
        } catch (Exception e) {
            log.error("搜索文件失败", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    ResponseStatus.BAD_REQUEST.getCode(),
                    e.getMessage()
            ));
        }
    }
    /**
     * 公共接口：下载文件（USER和ADMIN都可以下载）
     */
    @GetMapping("/download/{fileId}")
    public void downloadFile(@PathVariable("fileId") Long fileId,
                             @RequestHeader(value = "Range", required = false) String rangeHeader,
                             HttpServletResponse response) {
        try {
            // 1. 获取文件信息
            FileInfoDTO fileInfo = fileStorageService.getFileDetail(fileId);
            Path filePath = fileStorageService.getFilePathById(fileId);

            if (filePath == null || !Files.exists(filePath)) {
                sendError(response, HttpStatus.NOT_FOUND, "文件不存在或已被删除");
                return;
            }

            // 2. 获取文件大小
            long fileSize = Files.size(filePath);
            long start = 0;
            long end = fileSize - 1;
            boolean isPartial = false;

            // 3. 解析Range头（支持分片下载）
            if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                isPartial = true;
                String range = rangeHeader.substring(6);
                String[] ranges = range.split("-");

                try {
                    start = Long.parseLong(ranges[0]);
                    if (ranges.length > 1 && !ranges[1].isEmpty()) {
                        end = Long.parseLong(ranges[1]);
                    }

                    // 验证范围有效性
                    if (start < 0 || start >= fileSize || end >= fileSize || start > end) {
                        response.setHeader("Content-Range", "bytes */" + fileSize);
                        sendError(response, HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE, "无效的范围请求");
                        return;
                    }

                    log.debug("分片下载: fileId={}, range={}-{}", fileId, start, end);

                } catch (NumberFormatException e) {
                    sendError(response, HttpStatus.BAD_REQUEST, "无效的Range格式");
                    return;
                }
            }

            // 4. 设置响应头
            long contentLength = end - start + 1;

            String encodedFileName = URLEncoder.encode(fileInfo.getFileName(), StandardCharsets.UTF_8.toString())
                    .replaceAll("\\+", "%20");

            response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename*=UTF-8''" + encodedFileName);

            // 重要：始终支持Range请求，即使这次是完整下载
            response.setHeader(HttpHeaders.ACCEPT_RANGES, "bytes");

            if (isPartial) {
                // 分片下载返回206
                response.setStatus(HttpStatus.PARTIAL_CONTENT.value());
                response.setHeader(HttpHeaders.CONTENT_RANGE,
                        String.format("bytes %d-%d/%d", start, end, fileSize));
            } else {
                // 完整下载返回200
                response.setStatus(HttpStatus.OK.value());
            }

            response.setHeader(HttpHeaders.CONTENT_LENGTH, String.valueOf(contentLength));

            // 5. 传输文件
            try (RandomAccessFile file = new RandomAccessFile(filePath.toFile(), "r");
                 ServletOutputStream outputStream = response.getOutputStream()) {

                file.seek(start);

                // 动态调整缓冲区大小
                int bufferSize = calculateBufferSize(contentLength);
                byte[] buffer = new byte[bufferSize];
                long remaining = contentLength;

                while (remaining > 0) {
                    int bytesToRead = (int) Math.min(bufferSize, remaining);
                    int bytesRead = file.read(buffer, 0, bytesToRead);

                    if (bytesRead == -1) {
                        break;
                    }

                    outputStream.write(buffer, 0, bytesRead);
                    remaining -= bytesRead;

                    // 定期刷新，避免内存占用过高
                    if (remaining % (5 * 1024 * 1024) == 0) { // 每5MB刷新一次
                        outputStream.flush();
                    }
                }

                outputStream.flush();

            } catch (ClientAbortException e) {
                log.debug("客户端中断下载: fileId={}", fileId);
                // 正常中断，不处理
            } catch (IOException e) {
                if (isConnectionAborted(e)) {
                    log.debug("连接中断: fileId={}", fileId);
                } else {
                    throw e;
                }
            }

            log.info("文件下载完成: fileId={}, size={}, partial={}, range={}-{}",
                    fileId, contentLength, isPartial, start, end);

        } catch (Exception e) {
            log.error("下载文件失败: fileId={}", fileId, e);
            sendError(response, HttpStatus.INTERNAL_SERVER_ERROR, "下载失败: " + e.getMessage());
        }
    }

    /**
     * 根据文件大小动态计算缓冲区大小
     */
    private int calculateBufferSize(long contentLength) {
        if (contentLength <= 10 * 1024 * 1024) { // <= 10MB
            return 8 * 1024; // 8KB
        } else if (contentLength <= 100 * 1024 * 1024) { // <= 100MB
            return 64 * 1024; // 64KB
        } else if (contentLength <= 1024 * 1024 * 1024) { // <= 1GB
            return 256 * 1024; // 256KB
        } else { // > 1GB
            return 512 * 1024; // 512KB
        }
    }

    /**
     * 检查是否是连接中断异常
     */
    private boolean isConnectionAborted(IOException e) {
        String message = e.getMessage();
        return message != null && (
                message.contains("Connection reset by peer") ||
                        message.contains("Broken pipe") ||
                        message.contains("Connection timed out") ||
                        e instanceof ClientAbortException
        );
    }

    private void sendError(HttpServletResponse response, HttpStatus status, String message) {
        try {
            if (!response.isCommitted()) {
                response.resetBuffer();
                response.setStatus(status.value());
                response.setContentType("text/plain;charset=UTF-8");
                response.getWriter().write(message);
            }
        } catch (IOException ex) {
            log.debug("无法写入错误响应，客户端可能已断开连接: {}", ex.getMessage());
        }
    }



    /**
     * ADMIN接口：检查分片是否存在
     */
    @GetMapping("/admin/check-chunk")
    public ResponseEntity<ApiResponse> checkChunkExists(
            @RequestParam("fileId") Long fileId,
            @RequestParam("chunkIndex") Integer chunkIndex) {
        try {
            boolean exists = fileStorageService.checkChunkExists(fileId, chunkIndex);
            Map<String, Object> result = new HashMap<>();
            result.put("exists", exists);
            result.put("fileId", fileId);
            result.put("chunkIndex", chunkIndex);
            return ResponseEntity.ok(
                    ApiResponse.success(
                            ResponseStatus.SUCCESS.getCode(),
                            ResponseStatus.SUCCESS.getMessage(),
                            result
                    )
            );
        } catch (Exception e) {
            log.error("检查分片失败", e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(
                            ResponseStatus.BAD_REQUEST.getCode(),
                            e.getMessage()
                    )
            );
        }
    }


    /**
     * 1. 检查文件状态
     */
    @PostMapping("/admin/check")
    public ResponseEntity<ApiResponse> checkFile(@RequestBody FileCheckRequest request) {
       try{
           System.out.println("接收到检查文件请求");
           System.out.println("request"+request.toString());
           FileCheckResult result = fileStorageService.checkFile(request);

           return ResponseEntity.ok(
                   ApiResponse.success(
                           ResponseStatus.SUCCESS.getCode(),
                           ResponseStatus.SUCCESS.getMessage(),
                           result
                   )
           );

       } catch (Exception e) {
           return ResponseEntity.badRequest().body(
                   ApiResponse.error(
                           ResponseStatus.BAD_REQUEST.getCode(),
                           e.getMessage()
                   )
           );
       }

    }

    /**
     * 2. 上传切片
     */
    @PostMapping("/admin/upload-chunk")
    public ResponseEntity<ApiResponse> uploadChunk(
            @RequestPart("chunk") MultipartFile chunk,
            @RequestPart("request") ChunkUploadRequest request // 其他参数封装为DTO
    ) {

        try {


            fileStorageService.uploadChunk(request,chunk);

            UploadResult result = new UploadResult();
            result.setChunkHash(request.getChunkHash());
            result.setChunkIndex(request.getChunkIndex());
            return ResponseEntity.ok(
                    ApiResponse.success(
                            ResponseStatus.SUCCESS.getCode(),
                            ResponseStatus.SUCCESS.getMessage(),
                            result
                    )
            );

        } catch (Exception e) {
            log.error("切片上传失败", e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(
                            ResponseStatus.BAD_REQUEST.getCode(),
                            e.getMessage()
                    )
            );
        }
    }

    /**
     * 3. 合并切片
     */
    @PostMapping("/admin/merge")
    public ResponseEntity<ApiResponse> mergeChunks(@RequestBody Long fileId) {
        try {
            FileInfo fileInfo = fileStorageService.mergeChunks(fileId);

            MergeResult result = new MergeResult();
            result.setSuccess(true);
            result.setFileId(fileInfo.getId());
            result.setFilePath(fileInfo.getFilePath());
            result.setFileSize(fileInfo.getFileSize());
            result.setMessage("文件合并成功");
            System.out.println("文件合并成功,返回result");
            return ResponseEntity.ok(
                    ApiResponse.success(
                            ResponseStatus.SUCCESS.getCode(),
                            ResponseStatus.SUCCESS.getMessage(),
                            result
                    )
            );

        } catch (Exception e) {
            log.error("文件合并失败", e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(
                            ResponseStatus.BAD_REQUEST.getCode(),
                            e.getMessage()
                    )
            );
        }
    }

    //删除文件
    @DeleteMapping("/admin/delete")
    public ResponseEntity<ApiResponse> deleteFile(@RequestParam("fileId") Long fileId) {
        Boolean result = fileStorageService.deleteFile(fileId);
        if(result) {
            return ResponseEntity.ok(
                    ApiResponse.success(
                            ResponseStatus.SUCCESS.getCode(),
                            ResponseStatus.SUCCESS.getMessage(),
                            result
                    ));
        }else{
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(
                            ResponseStatus.BAD_REQUEST.getCode(),
                            "删除文件失败"
                    )
            );
        }
    }

    /**
     * ADMIN接口：修改文件分类（仅允许修改category字段）
     */
    @PutMapping("/admin/update-category")
    public ResponseEntity<ApiResponse> updateFileCategory(
            @RequestParam("fileId") Long fileId,
            @RequestParam("newCategory") String newCategory) {
        try {
            // 1. 参数校验
            if (fileId == null || fileId <= 0) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error(
                                ResponseStatus.BAD_REQUEST.getCode(),
                                "文件ID不能为空且必须为正整数"
                        )
                );
            }
            if (newCategory == null || newCategory.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error(
                                ResponseStatus.BAD_REQUEST.getCode(),
                                "新分类不能为空"
                        )
                );
            }
            newCategory = newCategory.trim(); // 去除首尾空格

            // 2. 调用Service修改分类
            boolean updateSuccess = fileStorageService.updateFileCategory(fileId, newCategory);

            // 3. 结果处理
            if (updateSuccess) {
                Map<String, Object> result = new HashMap<>();
                result.put("fileId", fileId);
                result.put("newCategory", newCategory);
                result.put("success", true);

                return ResponseEntity.ok(
                        ApiResponse.success(
                                ResponseStatus.SUCCESS.getCode(),
                                "文件分类修改成功",
                                result
                        )
                );
            } else {
                return ResponseEntity.badRequest().body(
                        ApiResponse.error(
                                ResponseStatus.BAD_REQUEST.getCode(),
                                "文件不存在或修改失败"
                        )
                );
            }

        } catch (Exception e) {
            log.error("修改文件分类失败: fileId={}, newCategory={}", fileId, newCategory, e);
            return ResponseEntity.badRequest().body(
                    ApiResponse.error(
                            ResponseStatus.BAD_REQUEST.getCode(),
                            "修改文件分类失败：" + e.getMessage()
                    )
            );
        }
    }

}