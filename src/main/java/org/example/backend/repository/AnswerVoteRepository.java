package org.example.backend.repository;

import org.example.backend.model.AnswerVote;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AnswerVoteRepository extends JpaRepository<AnswerVote, Long> {
    // 根据用户ID和回答ID查询已有投票
    Optional<AnswerVote> findByUserIdAndAnswerId(Long userId, Long answerId);

    // 新增：统计指定回答的点赞数（vote_type = true）
    Integer countByAnswerIdAndVoteType(Long answerId, Boolean voteType);
}