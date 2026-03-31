package org.example.backend.repository;

import org.example.backend.model.FileChunkRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface FileChunkRecordRepository extends JpaRepository<FileChunkRecord, Long> {

    // 根据文件ID查询所有切片
    List<FileChunkRecord> findByFileId(Long fileId);

    // 根据文件ID和切片索引查询
    Optional<FileChunkRecord> findByFileIdAndChunkIndex(Long fileId, Integer chunkIndex);

    // 根据文件ID和切片哈希查询
    List<FileChunkRecord> findByFileIdAndChunkHash(Long fileId, String chunkHash);

    // 统计文件已上传的切片数量
    @Query("SELECT COUNT(c) FROM FileChunkRecord c WHERE c.fileId = :fileId")
    Integer countByFileId(@Param("fileId") Long fileId);

    // 删除文件的所有切片记录
    @Modifying
    @Transactional
    @Query("DELETE FROM FileChunkRecord c WHERE c.fileId = :fileId")
    void deleteByFileId(@Param("fileId") Long fileId);

    // 批量查询已上传的切片索引
    @Query("SELECT c.chunkIndex FROM FileChunkRecord c WHERE c.fileId = :fileId")
    List<Integer> findChunkIndexesByFileId(@Param("fileId") Long fileId);
}