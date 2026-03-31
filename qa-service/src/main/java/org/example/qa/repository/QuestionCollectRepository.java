package org.example.qa.repository;

import org.example.qa.model.Question;
import org.example.qa.model.QuestionCollect;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface QuestionCollectRepository extends JpaRepository<QuestionCollect, Long> {

    // 判断用户是否收藏了某个问题
    boolean existsByUserIdAndQuestionId(Long userId, Long questionId);

    // 根据用户ID和问题ID查询收藏记录
    Optional<QuestionCollect> findByUserIdAndQuestionId(Long userId, Long questionId);

    // 删除用户对某个问题的收藏
    void deleteByUserIdAndQuestionId(Long userId, Long questionId);

    // 查询用户收藏的所有问题（分页）
    @Query("SELECT q FROM Question q " +
            "JOIN QuestionCollect c ON q.id = c.questionId " +
            "WHERE c.userId = :userId " +
            "ORDER BY c.createdTime DESC")
    Page<Question> findCollectedQuestionsByUserId(@Param("userId") Long userId, Pageable pageable);

    // 查询用户收藏的问题数量
    long countByUserId(Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);

    void deleteByIdAndUserId(Long id, Long userId);
}
