package org.example.backend.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;


@Entity
@Table(name = "file_chunk_record",
        indexes = {
                @Index(name = "idx_record_id", columnList = "file_id"),
                @Index(name = "idx_record_chunk", columnList = "file_id, chunk_index"),
                @Index(name = "idx_record_hash", columnList = "file_id, chunk_hash")
        },
        // 核心修正：将唯一约束放在 @Table 的 uniqueConstraints 属性中
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_record_chunk", columnNames = {"file_id", "chunk_index"})
        })
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FileChunkRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_id", nullable = false)
    private Long fileId;

    @Column(name = "chunk_index", nullable = false)
    private Integer chunkIndex;

    @Column(name = "chunk_hash", nullable = false, length = 64)
    private String chunkHash;

    @Column(name = "chunk_size", nullable = false)
    private Long chunkSize;

    @Column(name = "chunk_path", nullable = false, length = 1000)
    private String chunkPath;

    @Column(name = "upload_time")
    @CreationTimestamp
    private LocalDateTime uploadTime;

    @Column(name = "upload_ip", length = 45)
    private String uploadIp;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id", insertable = false, updatable = false)
    private FileInfo fileInfo;
}