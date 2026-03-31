package org.example.backend.repository;

import org.example.backend.model.FileInfo;
import org.example.backend.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface FileInfoRepository extends JpaRepository<FileInfo, Long> {
    // 按分类查询已完成的文件
    Page<FileInfo> findByCategory(String category, Pageable pageable);
    // 搜索文件
    @Query("SELECT f FROM FileInfo f WHERE " +
            "(:keyword IS NULL OR :keyword = '') " +
            "OR (" +
            "   f.fileName LIKE CONCAT('%', SUBSTRING(:keyword, 1, 1), '%') " +
            "   AND (LENGTH(:keyword) < 2 OR f.fileName LIKE CONCAT('%', SUBSTRING(:keyword, 2, 1), '%')) " +
            "   AND (LENGTH(:keyword) < 3 OR f.fileName LIKE CONCAT('%', SUBSTRING(:keyword, 3, 1), '%')) " +
            "   AND (LENGTH(:keyword) < 4 OR f.fileName LIKE CONCAT('%', SUBSTRING(:keyword, 4, 1), '%')) " +
            "   AND (LENGTH(:keyword) < 5 OR f.fileName LIKE CONCAT('%', SUBSTRING(:keyword, 5, 1), '%')) " +
            ")")
    List<FileInfo> searchFiles(@Param("keyword") String keyword);


    // 根据MD5、文件名和文件大小查找已完成的文件
    @Query("SELECT f FROM FileInfo f WHERE f.md5 = :md5 AND f.fileName = :fileName " +
            "AND f.fileSize = :fileSize AND f.uploadStatus = 2")
    Optional<FileInfo> findByMd5AndFileNameAndFileSizeAndCompleted(
            @Param("md5") String md5,
            @Param("fileName") String fileName,
            @Param("fileSize") Long fileSize);

    // 根据MD5查找未完成的文件
    @Query("SELECT f FROM FileInfo f WHERE f.md5 = :md5 AND f.uploadStatus != 2")
    List<FileInfo> findUnfinishedByMd5(@Param("md5") String md5);

    // 根据MD5查找（用于去重检查）
    @Query("SELECT f FROM FileInfo f WHERE f.md5 = :md5")
    List<FileInfo> findByMd5(@Param("md5") String md5);

    // 更新已上传切片数量
    @Modifying
    @Transactional
    @Query("UPDATE FileInfo f SET f.uploadedChunks = f.uploadedChunks + 1 WHERE f.id = :fileId")
    void incrementUploadedChunks(@Param("fileId") Long fileId);

    // 更新上传状态
    @Modifying
    @Transactional
    @Query("UPDATE FileInfo f SET f.uploadStatus = :status WHERE f.id = :fileId")
    void updateUploadStatus(@Param("fileId") Long fileId, @Param("status") Integer status);

    // 根据创建时间和用户ID查询
    List<FileInfo> findByCreateTimeBetweenAndUserId(LocalDateTime start, LocalDateTime end, Long userId);


}