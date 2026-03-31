package org.example.qa.repository;

import org.example.qa.model.Answer;
import org.example.qa.model.AnswerVote;
import org.example.qa.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.function.BiConsumer;

public interface AnswerVoteRepository extends JpaRepository<AnswerVote, Long> {
    Integer countByAnswerAndVoteType(Answer answer, Boolean voteType);
    Integer countByAnswerIdAndVoteType(Long answerId, Boolean voteType);
    void deleteAllByAnswer(Answer answer);
    
    // 根据用户和回答查询已有投票
    // 修改：UserID -> UserId, AnswerID -> AnswerId
    Optional<AnswerVote> findByUserIdAndAnswerId(Long userId, Long answerId);
}