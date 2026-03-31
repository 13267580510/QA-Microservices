package org.example.qa.repository;

import org.example.qa.model.QuestionVote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface QuestionVoteRepository extends JpaRepository<QuestionVote, Long> {

    // 根据用户ID和问题ID查询投票记录
    Optional<QuestionVote> findByUserIdAndQuestionId(Long userId, Long questionId);

    // 统计问题的点赞数 - 使用 questionId 字段
    @Query("SELECT COUNT(v) FROM QuestionVote v WHERE v.questionId = :questionId AND v.voteType = true")
    int countLikesByQuestionId(@Param("questionId") Long questionId);

    // 统计问题的点踩数 - 使用 questionId 字段
    @Query("SELECT COUNT(v) FROM QuestionVote v WHERE v.questionId = :questionId AND v.voteType = false")
    int countDislikesByQuestionId(@Param("questionId") Long questionId);

    // 检查是否存在指定投票记录

    // 检查用户是否已经对某个问题投了指定类型的票
    Boolean existsByUserIdAndQuestionIdAndVoteType(Long userId, Long questionId, Boolean voteType);

    // 可选：删除投票记录
    void deleteByUserIdAndQuestionId(Long userId, Long questionId);

    // 可选：获取用户的投票类型
    @Query("SELECT v.voteType FROM QuestionVote v WHERE v.userId = :userId AND v.questionId = :questionId")
    Boolean findVoteTypeByUserIdAndQuestionId(@Param("userId") Long userId, @Param("questionId") Long questionId);

    Boolean existsByUserIdAndQuestionId(Long userId, Long questionId);
}