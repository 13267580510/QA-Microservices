package org.example.backend.model;


import jakarta.persistence.*;
import lombok.Data;

@Entity
// 新增唯一索引：避免同一用户对同一回答重复投票（解决你之前的Duplicate entry报错）
@Table(uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_answer", columnNames = {"user_id", "answer_id"})
})
@Data
public class AnswerVote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 关联用户
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 关联回答
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "answer_id", nullable = false)
    private Answer answer;

    // 投票类型：true=点赞，false=点踩
    @Column(name = "vote_type", nullable = false)
    private Boolean voteType;
}