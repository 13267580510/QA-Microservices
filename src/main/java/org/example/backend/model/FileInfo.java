// FileInfo.java
package org.example.backend.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;


@Entity
@Table(name = "file_info")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FileInfo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_name", nullable = false, length = 500)
    private String fileName;

    @Column(name = "file_path", nullable = false, length = 1000)
    private String filePath;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    @Column(name = "file_size")
    private Long fileSize;

    //分片总数
    @Setter
    @Getter
    @Column(name = "chunk_count")
    private Integer chunkCount;


    //已上传分片数
    @Column(name = "uploaded_chunks")
    private Integer uploadedChunks = 0;

    @Column(name = "md5", length = 100)
    private String md5;

    @Column(name = "create_time")
    @CreationTimestamp
    private LocalDateTime createTime;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "upload_ip", length = 45)
    private String uploadIp;

    // 新增字段
    @Column(name = "upload_status")
    private Integer uploadStatus = 0; // 0-初始化, 1-上传中, 2-已完成, 3-失败

}
