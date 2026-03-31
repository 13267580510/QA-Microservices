package org.example.qa.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "answer_vote")
public class AnswerVote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "answer_id")
    private Answer answer;
    
    @Column(name = "user_id")
    private Long userId;
    
    @Column(name = "vote_type")
    private Boolean voteType; // 1 for upvote, -1 for downvote
    
    @Column(name = "vote_time")
    private LocalDateTime voteTime = LocalDateTime.now();
}
