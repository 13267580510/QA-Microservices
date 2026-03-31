package org.example.qa.repository;

import org.example.qa.model.Answer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AnswerRepository extends JpaRepository<Answer, Long> {
    Page<Answer> findByQuestionId(Long questionId, Pageable pageable);
    Page<Answer> findByUserId(Long userId, Pageable pageable);  // 修正这里
    Integer countByQuestionId(Long questionId);
}
