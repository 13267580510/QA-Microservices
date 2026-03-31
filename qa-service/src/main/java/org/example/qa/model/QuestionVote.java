package org.example.qa.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "question_vote")
@Data
public class QuestionVote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "question_id")
    private Long questionId;  // 直接存储问题ID

    @Column(name = "user_id")
    private Long userId;      // 直接存储用户ID


    @Column(name = "vote_type")
    private Boolean voteType; // true: 点赞, false: 点踩

    @CreationTimestamp
    @Column(name = "created_time", updatable = false, nullable = false)
    private LocalDateTime createdTime;

}