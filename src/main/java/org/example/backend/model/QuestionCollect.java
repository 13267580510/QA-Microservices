package org.example.backend.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "question_collect",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "question_id"})) // 唯一索引，防止重复收藏
public class QuestionCollect {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "question_id", nullable = false)
    private Long questionId;

    @Column(name = "created_time", nullable = false, updatable = false)
    private LocalDateTime createdTime;

    // 可选：关联用户和问题实体（方便查询）
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", insertable = false, updatable = false)
    private Question question;

    @PrePersist
    public void prePersist() {
        this.createdTime = LocalDateTime.now();
    }
}