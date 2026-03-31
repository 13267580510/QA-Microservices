package org.example.qa.repository;

import org.example.qa.model.AnswerComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AnswerCommentRepository extends JpaRepository<AnswerComment, Long> {
    List<AnswerComment> findByAnswerId(Long answerId);
    void deleteAllByAnswerId(Long answerId);
    List<AnswerComment> findByParentCommentId(Long parentCommentId);
    // 修改这里：parentCommentId -> parentComment
    List<AnswerComment> findByAnswerIdAndParentCommentIdIsNull(Long answerId); // 查询回答的一级评论
    Page<AnswerComment> findByUserId(Long userId, Pageable pageable);
    List<AnswerComment> findByUserId(Long userId);
}
